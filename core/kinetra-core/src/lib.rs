mod analytics;
mod body;
pub use body::{
    validate_body_measurements, BodyProfile, BodyProfileStatus, BodySex, BodyValidation,
};
mod engine;
mod journal;
mod models;
mod sharing;
pub mod wire;
pub use analytics::summarize_dashboard;
pub use models::*;

/// A resolved region is offered once a previous saved workout exists there.
/// The platform owns the visit ledger and persists the one-time decision.
#[uniffi::export]
pub fn offline_region_offer_eligible(previous_saved_visits: u64, decision_recorded: bool) -> bool {
    previous_saved_visits > 0 && !decision_recorded
}

use engine::State;
use rusqlite::{params, Connection, OptionalExtension};
use std::sync::Mutex;

uniffi::setup_scaffolding!();

#[derive(uniffi::Object)]
pub struct ActivityCore {
    connection: Mutex<Connection>,
    user_id: String,
}

#[derive(uniffi::Record)]
pub struct RouteBatch {
    pub cursor: i64,
    pub points: Vec<RoutePoint>,
}

impl ActivityCore {
    fn lock(&self) -> Result<std::sync::MutexGuard<'_, Connection>, CoreError> {
        self.connection.lock().map_err(|_| CoreError::Storage)
    }

    fn state(&self, db: &Connection, session: &str) -> Result<State, CoreError> {
        let json: String = db
            .query_row(
                "SELECT checkpoint FROM activities WHERE id=?1 AND user_id=?2",
                params![session, self.user_id],
                |r| r.get(0),
            )
            .optional()?
            .ok_or(CoreError::NotFound)?;
        Ok(serde_json::from_str(&json)?)
    }

    fn persist(db: &Connection, state: &State) -> Result<(), CoreError> {
        db.execute(
            "UPDATE activities SET checkpoint=?1, active=?2, saved=?3 WHERE id=?4",
            params![
                serde_json::to_string(state)?,
                state.active(),
                state.snapshot.phase == Phase::Saved,
                state.snapshot.session_id
            ],
        )?;
        Ok(())
    }
}

#[uniffi::export]
impl ActivityCore {
    #[uniffi::constructor]
    pub fn open(path: String, user_id: String) -> Result<Self, CoreError> {
        if user_id.is_empty() || path.is_empty() {
            return Err(CoreError::InvalidInput);
        }
        let connection = Connection::open(path)?;
        connection.busy_timeout(std::time::Duration::from_secs(5))?;
        let version: i64 = connection.query_row("PRAGMA user_version", [], |r| r.get(0))?;
        if version > 6 {
            return Err(CoreError::Storage);
        }
        connection.execute_batch("PRAGMA journal_mode=WAL;
            PRAGMA synchronous=FULL;
            PRAGMA foreign_keys=ON;
            CREATE TABLE IF NOT EXISTS activities (
                id TEXT PRIMARY KEY, user_id TEXT NOT NULL, started_utc_ms INTEGER NOT NULL,
                active INTEGER NOT NULL, saved INTEGER NOT NULL DEFAULT 0, checkpoint TEXT NOT NULL);
            CREATE UNIQUE INDEX IF NOT EXISTS one_active_per_user ON activities(user_id) WHERE active=1;
            CREATE INDEX IF NOT EXISTS history ON activities(user_id, saved, started_utc_ms DESC);
            CREATE TABLE IF NOT EXISTS commands (
                command_id TEXT NOT NULL, session_id TEXT NOT NULL REFERENCES activities(id),
                kind TEXT NOT NULL, PRIMARY KEY(session_id, command_id));
            CREATE TABLE IF NOT EXISTS gps_points (
                id INTEGER PRIMARY KEY, session_id TEXT NOT NULL REFERENCES activities(id),
                point TEXT NOT NULL);
            CREATE INDEX IF NOT EXISTS route ON gps_points(session_id, id);
            ")?;
        // Additive migration: keep existing checkpoints, route points and owners.
        let has_sample: bool = connection
            .prepare("PRAGMA table_info(gps_points)")?
            .query_map([], |row| row.get::<_, String>(1))?
            .collect::<Result<Vec<_>, _>>()?
            .iter()
            .any(|column| column == "sample");
        if !has_sample {
            connection.execute_batch("ALTER TABLE gps_points ADD COLUMN sample TEXT;")?;
        }
        // V3 adds an optional active-time checkpoint field. Existing unknown
        // values remain absent/None; v2 apps must not reopen and erase it.
        journal::migrate(&connection)?;
        sharing::migrate(&connection)?;
        body::migrate(&connection)?;
        connection.pragma_update(None, "user_version", 6)?;
        Ok(Self {
            connection: Mutex::new(connection),
            user_id,
        })
    }

    // Explicit fields keep the first UniFFI contract usable from Kotlin and Swift.
    #[allow(clippy::too_many_arguments)]
    pub fn start(
        &self,
        session_id: String,
        command_id: String,
        sport: Sport,
        utc_ms: i64,
        mono_ms: i64,
        boot_id: String,
        timezone_id: String,
    ) -> Result<ActivitySnapshot, CoreError> {
        if session_id.is_empty()
            || command_id.is_empty()
            || boot_id.is_empty()
            || timezone_id.is_empty()
            || mono_ms < 0
            || utc_ms < 0
        {
            return Err(CoreError::InvalidInput);
        }
        let mut db = self.lock()?;
        let tx = db.transaction()?;
        if let Ok(existing) = self.state(&tx, &session_id) {
            let found: bool = tx.query_row("SELECT EXISTS(SELECT 1 FROM commands WHERE session_id=?1 AND command_id=?2 AND kind='Start')",
                params![session_id, command_id], |r| r.get(0))?;
            if found && existing.snapshot.sport == sport {
                return Ok(existing.snapshot);
            }
            return Err(CoreError::InvalidTransition);
        }
        let active: bool = tx.query_row(
            "SELECT EXISTS(SELECT 1 FROM activities WHERE user_id=?1 AND active=1)",
            [&self.user_id],
            |r| r.get(0),
        )?;
        if active {
            return Err(CoreError::AlreadyActive);
        }
        let mut state = State::new(
            session_id.clone(),
            sport,
            utc_ms,
            mono_ms,
            boot_id,
            timezone_id,
        );
        state.energy_model_version = 1;
        state.energy_weight_kg = Some(
            self.body_from_db(&tx)?
                .profile
                .map(|p| p.weight_kg)
                .unwrap_or(57.0),
        );
        tx.execute("INSERT INTO activities(id,user_id,started_utc_ms,active,checkpoint) VALUES(?1,?2,?3,1,?4)",
            params![session_id, self.user_id, utc_ms, serde_json::to_string(&state)?])?;
        tx.execute(
            "INSERT INTO commands VALUES(?1,?2,'Start')",
            params![command_id, session_id],
        )?;
        journal::grant_start(&tx, &self.user_id, &session_id, utc_ms)?;
        tx.commit()?;
        Ok(state.snapshot)
    }

    pub fn command(&self, command: SessionCommand) -> Result<ActivitySnapshot, CoreError> {
        if command.command_id.is_empty() {
            return Err(CoreError::InvalidInput);
        }
        let mut db = self.lock()?;
        let tx = db.transaction()?;
        let mut state = self.state(&tx, &command.session_id)?;
        let previous: Option<String> = tx
            .query_row(
                "SELECT kind FROM commands WHERE session_id=?1 AND command_id=?2",
                params![command.session_id, command.command_id],
                |r| r.get(0),
            )
            .optional()?;
        let kind = format!("{:?}", command.kind);
        if let Some(previous) = previous {
            if previous != kind {
                return Err(CoreError::InvalidInput);
            }
            return Ok(state.snapshot);
        }
        state.command(&command)?;
        Self::persist(&tx, &state)?;
        tx.execute(
            "INSERT INTO commands VALUES(?1,?2,?3)",
            params![command.command_id, command.session_id, kind],
        )?;
        tx.commit()?;
        Ok(state.snapshot)
    }

    pub fn ingest(
        &self,
        session_id: String,
        sample: LocationSample,
    ) -> Result<ActivitySnapshot, CoreError> {
        let mut db = self.lock()?;
        let tx = db.transaction()?;
        let mut state = self.state(&tx, &session_id)?;
        if let Some(point) = state.sample(sample.clone())? {
            tx.execute(
                "INSERT INTO gps_points(session_id,point,sample) VALUES(?1,?2,?3)",
                params![
                    session_id,
                    serde_json::to_string(&point)?,
                    serde_json::to_string(&sample)?
                ],
            )?;
        }
        Self::persist(&tx, &state)?;
        tx.commit()?;
        Ok(state.snapshot)
    }

    pub fn tick(
        &self,
        session_id: String,
        mono_ms: i64,
        boot_id: String,
    ) -> Result<ActivitySnapshot, CoreError> {
        let db = self.lock()?;
        let mut state = self.state(&db, &session_id)?;
        state.advance(mono_ms, &boot_id)?;
        Self::persist(&db, &state)?;
        Ok(state.snapshot)
    }

    pub fn active_session(&self) -> Result<Option<ActivitySnapshot>, CoreError> {
        let db = self.lock()?;
        let json: Option<String> = db
            .query_row(
                "SELECT checkpoint FROM activities WHERE user_id=?1 AND active=1",
                [&self.user_id],
                |r| r.get(0),
            )
            .optional()?;
        json.map(|s| {
            serde_json::from_str::<State>(&s)
                .map(|s| s.snapshot)
                .map_err(Into::into)
        })
        .transpose()
    }

    pub fn recover(
        &self,
        session_id: String,
        mono_ms: i64,
        boot_id: String,
    ) -> Result<ActivitySnapshot, CoreError> {
        if mono_ms < 0 || boot_id.is_empty() {
            return Err(CoreError::InvalidInput);
        }
        let db = self.lock()?;
        let mut state = self.state(&db, &session_id)?;
        if !state.active() {
            return Err(CoreError::InvalidTransition);
        }
        state.recover(mono_ms, boot_id);
        Self::persist(&db, &state)?;
        Ok(state.snapshot)
    }

    pub fn history(&self) -> Result<Vec<ActivitySnapshot>, CoreError> {
        let db = self.lock()?;
        let mut stmt = db.prepare("SELECT checkpoint FROM activities WHERE user_id=?1 AND saved=1 ORDER BY started_utc_ms DESC, id")?;
        let rows = stmt.query_map([&self.user_id], |r| r.get::<_, String>(0))?;
        rows.map(|r| Ok(serde_json::from_str::<State>(&r?)?.snapshot))
            .collect()
    }

    pub fn route_since(&self, session_id: String, cursor: i64) -> Result<RouteBatch, CoreError> {
        let db = self.lock()?;
        self.state(&db, &session_id)?; // Ownership check, including direct links.
        let mut stmt = db.prepare(
            "SELECT id,point FROM gps_points WHERE session_id=?1 AND id>?2 ORDER BY id LIMIT 1000",
        )?;
        let rows = stmt.query_map(params![session_id, cursor], |r| {
            Ok((r.get::<_, i64>(0)?, r.get::<_, String>(1)?))
        })?;
        let mut batch = RouteBatch {
            cursor,
            points: vec![],
        };
        for row in rows {
            let (id, json) = row?;
            batch.cursor = id;
            batch.points.push(serde_json::from_str(&json)?);
        }
        Ok(batch)
    }
}
