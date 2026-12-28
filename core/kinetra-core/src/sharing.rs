use crate::*;
use chrono::{DateTime, NaiveDate, Utc};
use rusqlite::{params, Connection, OptionalExtension};
use std::collections::BTreeSet;

pub(crate) fn migrate(db: &Connection) -> Result<(), CoreError> {
    db.execute_batch("CREATE TABLE IF NOT EXISTS story_layouts (
        media_id TEXT NOT NULL REFERENCES media(id), aspect TEXT NOT NULL,
        enabled INTEGER NOT NULL, center_x REAL NOT NULL, center_y REAL NOT NULL, scale REAL NOT NULL,
        PRIMARY KEY(media_id,aspect));
        CREATE TABLE IF NOT EXISTS recap_positions (
        user_id TEXT NOT NULL, period TEXT NOT NULL, session_id TEXT NOT NULL REFERENCES activities(id),
        page INTEGER NOT NULL, center_x REAL NOT NULL, center_y REAL NOT NULL,
        PRIMARY KEY(user_id,period,session_id,page));")?;
    Ok(())
}

fn local_day(state: &ActivitySnapshot) -> Result<String, CoreError> {
    let instant = DateTime::<Utc>::from_timestamp_millis(state.started_utc_ms)
        .ok_or(CoreError::InvalidInput)?;
    // Java ZoneId may persist UTC/GMT or a fixed offset instead of an IANA name.
    if let Ok(zone) = state.timezone_id.parse::<chrono_tz::Tz>() {
        return Ok(instant.with_timezone(&zone).date_naive().to_string());
    }
    let name = state
        .timezone_id
        .trim_start_matches("GMT")
        .trim_start_matches("UTC");
    if name.is_empty() || name == "Z" {
        return Ok(instant.date_naive().to_string());
    }
    if let Ok(offset) = name.parse::<chrono::FixedOffset>() {
        return Ok(instant.with_timezone(&offset).date_naive().to_string());
    }
    Err(CoreError::InvalidInput) // Do not silently assign an unknown zone to the wrong day.
}

impl ActivityCore {
    fn share_from_db(
        &self,
        db: &Connection,
        session: &str,
        hide: bool,
    ) -> Result<ShareSnapshot, CoreError> {
        let state = self.state(db, session)?.snapshot;
        if state.phase != Phase::Saved {
            return Err(CoreError::InvalidTransition);
        }
        let mut statement =
            db.prepare("SELECT point FROM gps_points WHERE session_id=?1 ORDER BY id")?;
        let rows = statement.query_map([session], |r| r.get::<_, String>(0))?;
        let mut points = Vec::new();
        for row in rows {
            points.push(serde_json::from_str::<RoutePoint>(&row?)?);
        }
        let route = if state.distance_m > 0.0 && state.moving_ms > 0 {
            normalize_route(&points, hide)
        } else {
            vec![]
        };
        Ok(ShareSnapshot {
            local_day: local_day(&state)?,
            session_id: state.session_id,
            started_utc_ms: state.started_utc_ms,
            timezone_id: state.timezone_id,
            sport: state.sport,
            distance_m: state.distance_m,
            moving_ms: state.moving_ms,
            pace_sec_per_km: (state.distance_m > 0.0 && state.moving_ms > 0)
                .then(|| state.moving_ms as f64 / state.distance_m),
            route,
        })
    }
}

#[uniffi::export]
impl ActivityCore {
    pub fn share_snapshot(
        &self,
        session_id: String,
        hide_endpoints: bool,
        utc_ms: i64,
    ) -> Result<ShareSnapshot, CoreError> {
        let db = self.lock()?;
        self.require_journal(&db, utc_ms)?;
        self.share_from_db(&db, &session_id, hide_endpoints)
    }

    pub fn recap_snapshot(
        &self,
        from_day: String,
        to_day: String,
        session_ids: Vec<String>,
        hide_endpoints: bool,
        utc_ms: i64,
    ) -> Result<RecapSnapshot, CoreError> {
        let from = NaiveDate::parse_from_str(&from_day, "%Y-%m-%d")
            .map_err(|_| CoreError::InvalidInput)?;
        let to =
            NaiveDate::parse_from_str(&to_day, "%Y-%m-%d").map_err(|_| CoreError::InvalidInput)?;
        if to < from || (to - from).num_days() > 366 || session_ids.len() > 2000 {
            return Err(CoreError::InvalidInput);
        }
        let db = self.lock()?;
        self.require_journal(&db, utc_ms)?;
        let mut sessions = Vec::new();
        for id in session_ids.into_iter().collect::<BTreeSet<_>>() {
            let snapshot = self.share_from_db(&db, &id, hide_endpoints)?;
            let day = NaiveDate::parse_from_str(&snapshot.local_day, "%Y-%m-%d")
                .map_err(|_| CoreError::InvalidInput)?;
            if day < from || day > to {
                return Err(CoreError::InvalidInput);
            }
            sessions.push(snapshot);
        }
        sessions.sort_by(|a, b| {
            (a.started_utc_ms, &a.session_id).cmp(&(b.started_utc_ms, &b.session_id))
        });
        Ok(RecapSnapshot {
            distance_m: sessions.iter().map(|s| s.distance_m).sum(),
            moving_ms: sessions.iter().map(|s| s.moving_ms).sum(),
            sessions,
        })
    }

    pub fn story_layout(
        &self,
        media_id: String,
        aspect: String,
        utc_ms: i64,
    ) -> Result<StoryLayout, CoreError> {
        let db = self.lock()?;
        self.require_journal(&db, utc_ms)?;
        let item = self.media_item(&db, &media_id)?;
        if self.state(&db, &item.session_id)?.snapshot.phase != Phase::Saved {
            return Err(CoreError::InvalidTransition);
        }
        Ok(db.query_row("SELECT enabled,center_x,center_y,scale FROM story_layouts WHERE media_id=?1 AND aspect=?2",params![media_id,aspect],
            |r| Ok(StoryLayout { enabled:r.get(0)?,center_x:r.get(1)?,center_y:r.get(2)?,scale:r.get(3)? })).optional()?.unwrap_or(StoryLayout { enabled:false,center_x:0.5,center_y:660.0/1920.0,scale:1.0 }))
    }

    pub fn save_story_layout(
        &self,
        media_id: String,
        aspect: String,
        layout: StoryLayout,
        utc_ms: i64,
    ) -> Result<(), CoreError> {
        if aspect.is_empty()
            || aspect.len() > 64
            || ![layout.center_x, layout.center_y, layout.scale]
                .iter()
                .all(|v| v.is_finite())
            || !(0.0..=1.0).contains(&layout.center_x)
            || !(0.0..=1.0).contains(&layout.center_y)
            || !(0.4..=1.8).contains(&layout.scale)
        {
            return Err(CoreError::InvalidInput);
        }
        let db = self.lock()?;
        self.require_journal(&db, utc_ms)?;
        let item = self.media_item(&db, &media_id)?;
        if self.state(&db, &item.session_id)?.snapshot.phase != Phase::Saved {
            return Err(CoreError::InvalidTransition);
        }
        db.execute("INSERT INTO story_layouts VALUES(?1,?2,?3,?4,?5,?6) ON CONFLICT(media_id,aspect) DO UPDATE SET enabled=excluded.enabled,center_x=excluded.center_x,center_y=excluded.center_y,scale=excluded.scale",
            params![media_id,aspect,layout.enabled,layout.center_x,layout.center_y,layout.scale])?;
        Ok(())
    }

    pub fn recap_positions(
        &self,
        period: String,
        utc_ms: i64,
    ) -> Result<Vec<RecapPosition>, CoreError> {
        let db = self.lock()?;
        self.require_journal(&db, utc_ms)?;
        let mut stmt = db.prepare("SELECT session_id,page,center_x,center_y FROM recap_positions WHERE user_id=?1 AND period=?2")?;
        let rows = stmt
            .query_map(params![self.user_id, period], |r| {
                Ok(RecapPosition {
                    session_id: r.get(0)?,
                    page: r.get(1)?,
                    center_x: r.get(2)?,
                    center_y: r.get(3)?,
                })
            })?
            .collect::<Result<Vec<_>, _>>()?;
        Ok(rows)
    }

    pub fn save_recap_positions(
        &self,
        period: String,
        positions: Vec<RecapPosition>,
        utc_ms: i64,
    ) -> Result<(), CoreError> {
        if period.is_empty() || period.len() > 128 || positions.len() > 2000 {
            return Err(CoreError::InvalidInput);
        }
        let mut db = self.lock()?;
        self.require_journal(&db, utc_ms)?;
        let tx = db.transaction()?;
        tx.execute(
            "DELETE FROM recap_positions WHERE user_id=?1 AND period=?2",
            params![self.user_id, period],
        )?;
        for p in positions {
            if p.page < 0
                || !p.center_x.is_finite()
                || !p.center_y.is_finite()
                || !(0.0..=1.0).contains(&p.center_x)
                || !(0.0..=1.0).contains(&p.center_y)
            {
                return Err(CoreError::InvalidInput);
            }
            if self.state(&tx, &p.session_id)?.snapshot.phase != Phase::Saved {
                return Err(CoreError::InvalidTransition);
            }
            tx.execute("INSERT INTO recap_positions VALUES(?1,?2,?3,?4,?5,?6) ON CONFLICT(user_id,period,session_id,page) DO UPDATE SET center_x=excluded.center_x,center_y=excluded.center_y",
                params![self.user_id,period,p.session_id,p.page,p.center_x,p.center_y])?;
        }
        tx.commit()?;
        Ok(())
    }
}

/// Simplify each continuous segment in projected metres, then normalize into a
/// square without stretching. Privacy removes the first/last 100 m of recorded
/// edges (GPS gaps are never counted as edges). Short routes disappear entirely.
pub(crate) fn normalize_route(points: &[RoutePoint], hide: bool) -> Vec<NormalizedRoutePoint> {
    let mut segments: Vec<Vec<&RoutePoint>> = Vec::new();
    let mut previous: Option<&RoutePoint> = None;
    let mut total = 0.0;
    let mut distances = Vec::new();
    for p in points {
        if !p.latitude.is_finite()
            || !p.longitude.is_finite()
            || p.latitude.abs() > 90.0
            || p.longitude.abs() > 180.0
        {
            previous = None;
            continue;
        }
        if let Some(last) = previous.filter(|last| last.segment == p.segment) {
            total +=
                crate::engine::distance(last.latitude, last.longitude, p.latitude, p.longitude);
        } else {
            segments.push(Vec::new());
        }
        segments.last_mut().unwrap().push(p);
        distances.push(total);
        previous = Some(p);
    }
    let mut index = 0;
    let mut projected: Vec<Vec<(f64, f64)>> = Vec::new();
    let origin = points
        .iter()
        .find(|p| p.longitude.is_finite())
        .map(|p| p.longitude)
        .unwrap_or(0.0);
    for line in segments {
        let mut out = Vec::new();
        for p in line {
            let d = distances[index];
            index += 1;
            if hide && (d < 100.0 || d > total - 100.0) {
                continue;
            }
            let mut longitude = p.longitude - origin;
            while longitude > 180.0 {
                longitude -= 360.0;
            }
            while longitude < -180.0 {
                longitude += 360.0;
            }
            let x = longitude.to_radians() * 6_378_137.0;
            let y = -(std::f64::consts::FRAC_PI_4
                + p.latitude.clamp(-85.05112878, 85.05112878).to_radians() / 2.0)
                .tan()
                .ln()
                * 6_378_137.0;
            out.push((x, y));
        }
        if out.len() >= 2 {
            projected.push(simplify(&out, 2.0));
        }
    }
    if projected.is_empty() {
        return vec![];
    }
    let min_x = projected
        .iter()
        .flatten()
        .map(|p| p.0)
        .fold(f64::INFINITY, f64::min);
    let max_x = projected
        .iter()
        .flatten()
        .map(|p| p.0)
        .fold(f64::NEG_INFINITY, f64::max);
    let min_y = projected
        .iter()
        .flatten()
        .map(|p| p.1)
        .fold(f64::INFINITY, f64::min);
    let max_y = projected
        .iter()
        .flatten()
        .map(|p| p.1)
        .fold(f64::NEG_INFINITY, f64::max);
    let span = (max_x - min_x).max(max_y - min_y);
    if span < 1.0 {
        return vec![];
    }
    projected
        .into_iter()
        .enumerate()
        .flat_map(|(segment, line)| {
            line.into_iter().map(move |(x, y)| NormalizedRoutePoint {
                x: ((x - (min_x + max_x) / 2.0) / span + 0.5).clamp(0.0, 1.0),
                y: ((y - (min_y + max_y) / 2.0) / span + 0.5).clamp(0.0, 1.0),
                segment: segment as i64,
            })
        })
        .collect()
}

fn simplify(points: &[(f64, f64)], tolerance: f64) -> Vec<(f64, f64)> {
    let mut keep = vec![false; points.len()];
    keep[0] = true;
    keep[points.len() - 1] = true;
    let mut stack = vec![(0, points.len() - 1)];
    while let Some((a, b)) = stack.pop() {
        let (dx, dy) = (points[b].0 - points[a].0, points[b].1 - points[a].1);
        let length = dx * dx + dy * dy;
        let mut best = (0.0, a);
        for i in a + 1..b {
            let t = if length > 0.0 {
                (((points[i].0 - points[a].0) * dx + (points[i].1 - points[a].1) * dy) / length)
                    .clamp(0.0, 1.0)
            } else {
                0.0
            };
            let distance =
                (points[i].0 - points[a].0 - t * dx).hypot(points[i].1 - points[a].1 - t * dy);
            if distance > best.0 {
                best = (distance, i);
            }
        }
        if best.0 > tolerance {
            keep[best.1] = true;
            stack.push((a, best.1));
            stack.push((best.1, b));
        }
    }
    points
        .iter()
        .zip(keep)
        .filter_map(|(p, keep)| keep.then_some(*p))
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;
    fn point(metres: f64, north: f64, segment: i64) -> RoutePoint {
        RoutePoint {
            latitude: (north / 6_371_000.0).to_degrees(),
            longitude: (metres / 6_371_000.0).to_degrees(),
            segment,
            elapsed_ms: 0,
        }
    }
    #[test]
    fn privacy_hides_short_routes_instead_of_drawing_fake_lines() {
        let points = vec![
            point(0.0, 0.0, 0),
            point(50.0, 0.0, 0),
            point(100.0, 0.0, 0),
        ];
        assert!(normalize_route(&points, true).is_empty());
        assert!(!normalize_route(&points, false).is_empty());
        assert!(normalize_route(&[point(0.0, 0.0, 0)], false).is_empty());
    }
    #[test]
    fn normalization_preserves_aspect_and_gps_gaps() {
        let points = vec![
            point(0.0, 0.0, 0),
            point(100.0, 0.0, 0),
            point(200.0, 50.0, 1),
            point(300.0, 50.0, 1),
        ];
        let route = normalize_route(&points, false);
        assert_eq!(route.len(), 4);
        assert_ne!(route[1].segment, route[2].segment);
        assert!(route.iter().all(|p| p.x.is_finite()
            && p.y.is_finite()
            && (0.0..=1.0).contains(&p.x)
            && (0.0..=1.0).contains(&p.y)));
        let span_y = route.iter().map(|p| p.y).fold(f64::NEG_INFINITY, f64::max)
            - route.iter().map(|p| p.y).fold(f64::INFINITY, f64::min);
        assert!((span_y - 1.0 / 6.0).abs() < 0.001);
    }
    #[test]
    fn invalid_points_break_segments_instead_of_joining_across_them() {
        let mut points = vec![
            point(0.0, 0.0, 0),
            point(50.0, 0.0, 0),
            point(100.0, 0.0, 0),
            point(150.0, 0.0, 0),
            point(200.0, 0.0, 0),
        ];
        points[2].latitude = f64::NAN;
        let route = normalize_route(&points, false);
        assert_eq!(route.len(), 4);
        assert_ne!(route[1].segment, route[2].segment);
    }
}
