use crate::{engine::State, *};
use rusqlite::{params, Connection, OptionalExtension};

const TRIAL_MS: i64 = 72 * 60 * 60 * 1000;

pub(crate) fn migrate(db: &Connection) -> Result<(), CoreError> {
    db.execute_batch("CREATE TABLE IF NOT EXISTS journal_access (
        user_id TEXT PRIMARY KEY, started_ms INTEGER NOT NULL, last_seen_ms INTEGER NOT NULL);
        INSERT OR IGNORE INTO journal_access SELECT user_id, MIN(started_utc_ms), MIN(started_utc_ms) FROM activities GROUP BY user_id;
        CREATE TABLE IF NOT EXISTS journal_grants (
        session_id TEXT PRIMARY KEY REFERENCES activities(id), allowed INTEGER NOT NULL);
        INSERT OR IGNORE INTO journal_grants SELECT a.id, a.started_utc_ms < j.started_ms + 259200000
        FROM activities a JOIN journal_access j ON a.user_id=j.user_id;
        CREATE TABLE IF NOT EXISTS verified_trial (
        user_id TEXT PRIMARY KEY, started_ms INTEGER NOT NULL, expires_ms INTEGER NOT NULL, verified_at_ms INTEGER NOT NULL);
        CREATE TABLE IF NOT EXISTS verified_membership (
        user_id TEXT PRIMARY KEY, lease_until_ms INTEGER NOT NULL, last_seen_ms INTEGER NOT NULL, verified_at_ms INTEGER NOT NULL);
        CREATE TABLE IF NOT EXISTS media (
        id TEXT PRIMARY KEY, session_id TEXT NOT NULL REFERENCES activities(id), kind TEXT NOT NULL,
        captured_ms INTEGER NOT NULL, distance_m REAL NOT NULL, latitude REAL, longitude REAL,
        duration_ms INTEGER, ready INTEGER NOT NULL DEFAULT 0);
        CREATE INDEX IF NOT EXISTS media_session ON media(session_id, ready, captured_ms, id);
        CREATE TABLE IF NOT EXISTS journal_notes (
        session_id TEXT PRIMARY KEY REFERENCES activities(id), note TEXT NOT NULL DEFAULT '', cover_id TEXT);")?;
    Ok(())
}

pub(crate) fn grant_start(
    db: &Connection,
    user: &str,
    session: &str,
    utc: i64,
) -> Result<(), CoreError> {
    db.execute(
        "INSERT OR IGNORE INTO journal_access VALUES(?1,?2,?2)",
        params![user, utc],
    )?;
    let access = access(db, user, utc)?;
    db.execute(
        "INSERT INTO journal_grants VALUES(?1,?2)",
        params![session, access.can_view_journal],
    )?;
    Ok(())
}

fn access(db: &Connection, user: &str, utc: i64) -> Result<JournalAccess, CoreError> {
    if utc < 0 {
        return Err(CoreError::InvalidInput);
    }
    let times: Option<(i64, i64)> = db
        .query_row(
            "SELECT started_ms,last_seen_ms FROM journal_access WHERE user_id=?1",
            [user],
            |r| Ok((r.get(0)?, r.get(1)?)),
        )
        .optional()?;
    let server_trial: Option<(i64, i64, i64)> = db
        .query_row(
            "SELECT started_ms,expires_ms,verified_at_ms FROM verified_trial WHERE user_id=?1",
            [user],
            |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?)),
        )
        .optional()?;
    let times = server_trial
        .map(|(started, _, seen)| (started, seen.max(times.map(|(_, s)| s).unwrap_or(0))))
        .or(times);
    let membership: Option<(i64, i64)> = db
        .query_row(
            "SELECT lease_until_ms,last_seen_ms FROM verified_membership WHERE user_id=?1",
            [user],
            |r| Ok((r.get(0)?, r.get(1)?)),
        )
        .optional()?;
    let membership_now = utc.max(membership.map(|(_, seen)| seen).unwrap_or(0));
    let paid = membership
        .map(|(until, _)| membership_now < until)
        .unwrap_or(false);
    if membership.is_some() {
        db.execute(
            "UPDATE verified_membership SET last_seen_ms=MAX(last_seen_ms,?1) WHERE user_id=?2",
            params![membership_now, user],
        )?;
    }
    let Some((started, seen)) = times else {
        return Ok(JournalAccess {
            trial_started_utc_ms: None,
            trial_expires_utc_ms: None,
            can_view_journal: paid,
        });
    };
    let now = utc.max(seen);
    db.execute(
        "UPDATE journal_access SET last_seen_ms=MAX(last_seen_ms,?1) WHERE user_id=?2",
        params![now, user],
    )?;
    let effective_now: i64 = db.query_row(
        "SELECT last_seen_ms FROM journal_access WHERE user_id=?1",
        [user],
        |r| r.get(0),
    )?;
    let expires = server_trial
        .map(|(_, expires, _)| expires)
        .unwrap_or_else(|| started.saturating_add(TRIAL_MS));
    Ok(JournalAccess {
        trial_started_utc_ms: Some(started),
        trial_expires_utc_ms: Some(expires),
        can_view_journal: paid || effective_now < expires,
    })
}

impl ActivityCore {
    pub(crate) fn require_journal(&self, db: &Connection, utc: i64) -> Result<(), CoreError> {
        if access(db, &self.user_id, utc)?.can_view_journal {
            Ok(())
        } else {
            Err(CoreError::AccessDenied)
        }
    }
    fn require_capture(&self, db: &Connection, state: &State, utc: i64) -> Result<(), CoreError> {
        // Access is checked even on direct calls. An eligible in-progress session
        // may finish its captures after trial expiry, but the next session cannot.
        let _ = access(db, &self.user_id, utc)?;
        let granted: bool = db.query_row(
            "SELECT allowed FROM journal_grants WHERE session_id=?1",
            [&state.snapshot.session_id],
            |r| r.get(0),
        )?;
        if !state.active() {
            return Err(CoreError::InvalidTransition);
        }
        if !granted {
            return Err(CoreError::AccessDenied);
        }
        Ok(())
    }
    pub(crate) fn media_in_session(
        &self,
        db: &Connection,
        session: &str,
    ) -> Result<Vec<MediaItem>, CoreError> {
        let mut statement = db.prepare("SELECT m.id,m.session_id,m.kind,m.captured_ms,m.distance_m,m.latitude,m.longitude,m.duration_ms
            FROM media m JOIN activities a ON m.session_id=a.id
            WHERE m.session_id=?1 AND a.user_id=?2 AND m.ready=1 AND (a.saved=1 OR a.active=1)
            ORDER BY m.captured_ms,m.id")?;
        let rows = statement.query_map(params![session, self.user_id], |r| {
            Ok(MediaItem {
                id: r.get(0)?,
                session_id: r.get(1)?,
                kind: if r.get::<_, String>(2)? == "Photo" {
                    MediaKind::Photo
                } else {
                    MediaKind::Video
                },
                captured_utc_ms: r.get(3)?,
                distance_m: r.get(4)?,
                latitude: r.get(5)?,
                longitude: r.get(6)?,
                duration_ms: r.get(7)?,
            })
        })?;
        Ok(rows.collect::<Result<Vec<_>, _>>()?)
    }

    pub(crate) fn media_item(&self, db: &Connection, id: &str) -> Result<MediaItem, CoreError> {
        db.query_row("SELECT m.id,m.session_id,m.kind,m.captured_ms,m.distance_m,m.latitude,m.longitude,m.duration_ms
            FROM media m JOIN activities a ON a.id=m.session_id WHERE m.id=?1 AND a.user_id=?2 AND m.ready=1 AND (a.saved=1 OR a.active=1)",
            params![id, self.user_id], |r| Ok(MediaItem { id: r.get(0)?, session_id: r.get(1)?,
                kind: if r.get::<_,String>(2)? == "Photo" { MediaKind::Photo } else { MediaKind::Video },
                captured_utc_ms: r.get(3)?, distance_m: r.get(4)?, latitude: r.get(5)?, longitude: r.get(6)?, duration_ms: r.get(7)? }))
            .optional()?.ok_or(CoreError::NotFound)
    }
}

#[uniffi::export]
impl ActivityCore {
    /// Platform must call only with a verified server response. A short offline lease is
    /// separate from the local trial and shared by all WAL readers for this diary owner.
    pub fn apply_verified_membership(
        &self,
        lease_until_ms: i64,
        server_now_ms: i64,
    ) -> Result<(), CoreError> {
        if server_now_ms < 0
            || lease_until_ms < 0
            || lease_until_ms > server_now_ms.saturating_add(86_400_000)
        {
            return Err(CoreError::InvalidInput);
        }
        let db = self.lock()?;
        db.execute(
            "INSERT INTO verified_membership VALUES(?1,?2,?3,?3)
            ON CONFLICT(user_id) DO UPDATE SET lease_until_ms=excluded.lease_until_ms,
            last_seen_ms=MAX(verified_membership.last_seen_ms,excluded.last_seen_ms),
            verified_at_ms=excluded.verified_at_ms
            WHERE excluded.verified_at_ms >= verified_membership.verified_at_ms",
            params![self.user_id, lease_until_ms, server_now_ms],
        )?;
        // An upgrade during an existing workout permits capture without restarting it.
        if access(&db, &self.user_id, server_now_ms)?.can_view_journal {
            db.execute(
                "UPDATE journal_grants SET allowed=1 WHERE session_id IN
                (SELECT id FROM activities WHERE user_id=?1 AND active=1)",
                [&self.user_id],
            )?;
        }
        Ok(())
    }

    pub fn apply_verified_trial(
        &self,
        started_ms: i64,
        expires_ms: i64,
        server_now_ms: i64,
    ) -> Result<(), CoreError> {
        if started_ms < 0
            || started_ms > server_now_ms
            || expires_ms != started_ms.saturating_add(TRIAL_MS)
        {
            return Err(CoreError::InvalidInput);
        }
        let db = self.lock()?;
        db.execute(
            "INSERT OR IGNORE INTO journal_access VALUES(?1,?2,?3)",
            params![self.user_id, started_ms, server_now_ms],
        )?;
        db.execute("INSERT INTO verified_trial VALUES(?1,?2,?3,?4)
            ON CONFLICT(user_id) DO UPDATE SET started_ms=MIN(verified_trial.started_ms,excluded.started_ms),
            expires_ms=MIN(verified_trial.expires_ms,excluded.expires_ms),verified_at_ms=excluded.verified_at_ms
            WHERE excluded.verified_at_ms>=verified_trial.verified_at_ms",params![self.user_id,started_ms,expires_ms,server_now_ms])?;
        Ok(())
    }

    pub fn journal_access(&self, utc_ms: i64) -> Result<JournalAccess, CoreError> {
        let db = self.lock()?;
        access(&db, &self.user_id, utc_ms)
    }

    pub fn can_capture(&self, session_id: String, utc_ms: i64) -> Result<bool, CoreError> {
        let db = self.lock()?;
        let state = self.state(&db, &session_id)?;
        match self.require_capture(&db, &state, utc_ms) {
            Ok(()) => Ok(true),
            Err(CoreError::AccessDenied | CoreError::InvalidTransition) => Ok(false),
            Err(e) => Err(e),
        }
    }

    pub fn reserve_media(&self, request: CaptureRequest) -> Result<MediaItem, CoreError> {
        if request.media_id.is_empty()
            || request.media_id.len() > 64
            || !request
                .media_id
                .bytes()
                .all(|c| c.is_ascii_alphanumeric() || c == b'-')
        {
            return Err(CoreError::InvalidInput);
        }
        let db = self.lock()?;
        let state = self.state(&db, &request.session_id)?;
        self.require_capture(&db, &state, request.utc_ms)?;
        if request.boot_id != state.boot_id
            || request.mono_ms < state.last_tick_ms
            || request.mono_ms < 0
        {
            return Err(CoreError::ClockChanged);
        }
        let location = state.anchor.as_ref().filter(|fix| {
            state.snapshot.gps_quality == GpsQuality::Good
                && request.mono_ms >= fix.mono_ms
                && request.mono_ms - fix.mono_ms <= 5_000
        });
        let item = MediaItem {
            id: request.media_id,
            session_id: request.session_id,
            kind: request.kind,
            captured_utc_ms: request.utc_ms,
            distance_m: state.snapshot.distance_m,
            latitude: location.map(|p| p.latitude),
            longitude: location.map(|p| p.longitude),
            duration_ms: None,
        };
        db.execute("INSERT INTO media(id,session_id,kind,captured_ms,distance_m,latitude,longitude) VALUES(?1,?2,?3,?4,?5,?6,?7)",
            params![item.id, item.session_id, format!("{:?}", item.kind), item.captured_utc_ms, item.distance_m, item.latitude, item.longitude])?;
        Ok(item)
    }

    pub fn complete_media(
        &self,
        media_id: String,
        duration_ms: Option<i64>,
    ) -> Result<(), CoreError> {
        let db = self.lock()?;
        let (session, kind, ready, existing_duration): (String,String,bool,Option<i64>) = db.query_row("SELECT m.session_id,m.kind,m.ready,m.duration_ms FROM media m JOIN activities a ON m.session_id=a.id WHERE m.id=?1 AND a.user_id=?2",
            params![media_id, self.user_id], |r| Ok((r.get(0)?,r.get(1)?,r.get(2)?,r.get(3)?))).optional()?.ok_or(CoreError::NotFound)?;
        let state = self.state(&db, &session)?;
        if state.snapshot.phase == Phase::Discarded {
            return Err(CoreError::InvalidTransition);
        }
        if (kind == "Video" && !duration_ms.is_some_and(|d| d > 0))
            || (kind == "Photo" && duration_ms.is_some())
        {
            return Err(CoreError::InvalidInput);
        }
        if ready {
            return if existing_duration == duration_ms {
                Ok(())
            } else {
                Err(CoreError::InvalidTransition)
            };
        }
        // Finalization may arrive after Finish, but cannot introduce a new capture.
        db.execute(
            "UPDATE media SET ready=1,duration_ms=?1 WHERE id=?2",
            params![duration_ms, media_id],
        )?;
        Ok(())
    }

    pub fn abandon_media(&self, media_id: String) -> Result<(), CoreError> {
        let db = self.lock()?;
        db.execute("DELETE FROM media WHERE id=?1 AND ready=0 AND session_id IN (SELECT id FROM activities WHERE user_id=?2)",params![media_id,self.user_id])?;
        Ok(())
    }

    /// Deletes a ready moment only from the owner's still-active workout.
    pub fn delete_active_media(
        &self,
        session_id: String,
        media_id: String,
    ) -> Result<MediaItem, CoreError> {
        let mut db = self.lock()?;
        let tx = db.transaction()?;
        if !self.state(&tx, &session_id)?.active() {
            return Err(CoreError::InvalidTransition);
        }
        let item = self.media_item(&tx, &media_id)?;
        if item.session_id != session_id {
            return Err(CoreError::NotFound);
        }
        tx.execute(
            "UPDATE journal_notes SET cover_id=NULL WHERE session_id=?1 AND cover_id=?2",
            params![session_id, media_id],
        )?;
        tx.execute("DELETE FROM story_layouts WHERE media_id=?1", [&media_id])?;
        tx.execute(
            "DELETE FROM media WHERE id=?1 AND session_id=?2",
            params![media_id, session_id],
        )?;
        tx.commit()?;
        Ok(item)
    }

    pub fn pending_media_ids(&self) -> Result<Vec<String>, CoreError> {
        let db = self.lock()?;
        let mut stmt = db.prepare("SELECT m.id FROM media m JOIN activities a ON m.session_id=a.id WHERE a.user_id=?1 AND m.ready=0")?;
        let ids = stmt
            .query_map([&self.user_id], |r| r.get::<_, String>(0))?
            .collect::<Result<Vec<_>, _>>()?;
        Ok(ids)
    }

    pub fn discarded_media_ids(&self, session_id: String) -> Result<Vec<String>, CoreError> {
        let db = self.lock()?;
        if self.state(&db, &session_id)?.snapshot.phase != Phase::Discarded {
            return Err(CoreError::InvalidTransition);
        }
        let mut stmt = db.prepare("SELECT id FROM media WHERE session_id=?1")?;
        let ids = stmt
            .query_map([session_id], |r| r.get::<_, String>(0))?
            .collect::<Result<Vec<_>, _>>()?;
        Ok(ids)
    }

    pub fn journal_history(&self, utc_ms: i64) -> Result<Vec<ActivitySnapshot>, CoreError> {
        {
            let db = self.lock()?;
            self.require_journal(&db, utc_ms)?;
        }
        self.history()
    }

    pub fn session_media(
        &self,
        session_id: String,
        utc_ms: i64,
    ) -> Result<Vec<MediaItem>, CoreError> {
        let db = self.lock()?;
        let state = self.state(&db, &session_id)?;
        self.require_journal(&db, utc_ms)?;
        if state.snapshot.phase == Phase::Discarded {
            return Err(CoreError::NotFound);
        }
        self.media_in_session(&db, &session_id)
    }

    pub fn authorized_media(&self, media_id: String, utc_ms: i64) -> Result<MediaItem, CoreError> {
        let db = self.lock()?;
        self.require_journal(&db, utc_ms)?;
        self.media_item(&db, &media_id)
    }

    pub fn journal_note(&self, session_id: String, utc_ms: i64) -> Result<JournalNote, CoreError> {
        let db = self.lock()?;
        self.state(&db, &session_id)?;
        self.require_journal(&db, utc_ms)?;
        Ok(db
            .query_row(
                "SELECT note,cover_id FROM journal_notes WHERE session_id=?1",
                [session_id],
                |r| {
                    Ok(JournalNote {
                        note: r.get(0)?,
                        cover_media_id: r.get(1)?,
                    })
                },
            )
            .optional()?
            .unwrap_or(JournalNote {
                note: String::new(),
                cover_media_id: None,
            }))
    }

    pub fn update_journal_note(
        &self,
        session_id: String,
        note: String,
        utc_ms: i64,
    ) -> Result<(), CoreError> {
        if note.chars().count() > 4000 {
            return Err(CoreError::InvalidInput);
        }
        let db = self.lock()?;
        let state = self.state(&db, &session_id)?;
        self.require_journal(&db, utc_ms)?;
        if state.snapshot.phase != Phase::Saved {
            return Err(CoreError::InvalidTransition);
        }
        db.execute("INSERT INTO journal_notes(session_id,note) VALUES(?1,?2) ON CONFLICT(session_id) DO UPDATE SET note=excluded.note",params![session_id,note])?;
        Ok(())
    }

    pub fn set_cover(
        &self,
        session_id: String,
        media_id: String,
        utc_ms: i64,
    ) -> Result<(), CoreError> {
        let db = self.lock()?;
        let state = self.state(&db, &session_id)?;
        self.require_journal(&db, utc_ms)?;
        let item = self.media_item(&db, &media_id)?;
        if state.snapshot.phase != Phase::Saved
            || item.session_id != session_id
            || item.kind != MediaKind::Photo
        {
            return Err(CoreError::InvalidInput);
        }
        db.execute("INSERT INTO journal_notes(session_id,cover_id) VALUES(?1,?2) ON CONFLICT(session_id) DO UPDATE SET cover_id=excluded.cover_id",params![session_id,media_id])?;
        Ok(())
    }
}
