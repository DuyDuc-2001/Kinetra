//! Shared statistics and calendar grouping. No platform/UI or route/media bytes cross this API.
use crate::{engine::State, *};
use chrono::{DateTime, Datelike, Days, NaiveDate, Utc};
use rusqlite::{params, OptionalExtension};
use std::collections::BTreeMap;

pub(crate) fn local_day(state: &ActivitySnapshot) -> Result<NaiveDate, CoreError> {
    let instant = DateTime::<Utc>::from_timestamp_millis(state.started_utc_ms)
        .ok_or(CoreError::InvalidInput)?;
    if let Ok(zone) = state.timezone_id.parse::<chrono_tz::Tz>() {
        return Ok(instant.with_timezone(&zone).date_naive());
    }
    let name = state
        .timezone_id
        .trim_start_matches("GMT")
        .trim_start_matches("UTC");
    if name.is_empty() || name == "Z" {
        return Ok(instant.date_naive());
    }
    if let Ok(offset) = name.parse::<chrono::FixedOffset>() {
        return Ok(instant.with_timezone(&offset).date_naive());
    }
    Err(CoreError::InvalidInput)
}
fn date(value: &str) -> Result<NaiveDate, CoreError> {
    let day = NaiveDate::parse_from_str(value, "%Y-%m-%d").map_err(|_| CoreError::InvalidInput)?;
    if !(1900..=9999).contains(&day.year()) || day.to_string() != value {
        return Err(CoreError::InvalidInput);
    }
    Ok(day)
}
impl ActivityTotals {
    fn empty() -> Self {
        Self {
            workout_count: 0,
            distance_m: 0.0,
            moving_ms: 0,
            active_ms: Some(0),
            estimated_kcal: 0.0,
        }
    }
    fn add(&mut self, activity: &ActivitySnapshot) -> Result<(), CoreError> {
        if !activity.distance_m.is_finite()
            || activity.distance_m < 0.0
            || !activity.estimated_kcal.is_finite()
            || activity.estimated_kcal < 0.0
            || activity.moving_ms < 0
            || activity.active_ms.is_some_and(|v| v < 0)
        {
            return Err(CoreError::InvalidInput);
        }
        self.workout_count = self
            .workout_count
            .checked_add(1)
            .ok_or(CoreError::InvalidInput)?;
        self.distance_m += activity.distance_m;
        self.estimated_kcal += activity.estimated_kcal;
        self.moving_ms = self
            .moving_ms
            .checked_add(activity.moving_ms)
            .ok_or(CoreError::InvalidInput)?;
        self.active_ms = match (self.active_ms, activity.active_ms) {
            (Some(total), Some(ms)) => Some(total.checked_add(ms).ok_or(CoreError::InvalidInput)?),
            _ => None,
        };
        if !self.distance_m.is_finite() || !self.estimated_kcal.is_finite() {
            return Err(CoreError::InvalidInput);
        }
        Ok(())
    }
}
fn dashboard(
    activities: impl IntoIterator<Item = Result<ActivitySnapshot, CoreError>>,
    today: &str,
) -> Result<DashboardSummary, CoreError> {
    let to = date(today)?;
    let from = to
        .checked_sub_days(Days::new(6))
        .ok_or(CoreError::InvalidInput)?;
    let mut result = DashboardSummary {
        from_day: from.to_string(),
        to_day: to.to_string(),
        totals: ActivityTotals::empty(),
        days: (0..7)
            .map(|offset| DailyTotals {
                day: (from + Days::new(offset)).to_string(),
                totals: ActivityTotals::empty(),
            })
            .collect(),
        sports: [Sport::Running, Sport::Walking, Sport::Cycling]
            .into_iter()
            .map(|sport| SportTotals {
                sport,
                totals: ActivityTotals::empty(),
            })
            .collect(),
    };
    for activity in activities {
        let activity = activity?;
        if activity.phase != Phase::Saved {
            continue;
        }
        let day = local_day(&activity)?;
        // Per-sport rows keep their existing all-time scope; the chart/week total is seven days.
        result
            .sports
            .iter_mut()
            .find(|row| row.sport == activity.sport)
            .unwrap()
            .totals
            .add(&activity)?;
        if day >= from && day <= to {
            result.totals.add(&activity)?;
            result.days[(day - from).num_days() as usize]
                .totals
                .add(&activity)?;
        }
    }
    Ok(result)
}

/// Pure API for adapters, tests and explicit preview fixtures. Production readers use the DB API.
#[uniffi::export]
pub fn summarize_dashboard(
    activities: Vec<ActivitySnapshot>,
    today: String,
) -> Result<DashboardSummary, CoreError> {
    dashboard(activities.into_iter().map(Ok), &today)
}

#[uniffi::export]
impl ActivityCore {
    /// Basic statistics remain available without journal/Premium access.
    pub fn dashboard_summary(&self, today: String) -> Result<DashboardSummary, CoreError> {
        date(&today)?;
        let db = self.lock()?;
        let mut statement = db.prepare("SELECT checkpoint FROM activities WHERE user_id=?1 AND saved=1 ORDER BY started_utc_ms,id")?;
        let rows = statement.query_map([&self.user_id], |row| row.get::<_, String>(0))?;
        dashboard(
            rows.map(|row| Ok(serde_json::from_str::<State>(&row?)?.snapshot)),
            &today,
        )
    }

    /// One owned, permission-checked month snapshot, with deterministic chronological entries.
    pub fn calendar_month(
        &self,
        month: String,
        sport: Option<Sport>,
        utc_ms: i64,
    ) -> Result<CalendarMonth, CoreError> {
        let first = date(&format!("{month}-01"))?;
        if month.len() != 7 {
            return Err(CoreError::InvalidInput);
        }
        let next = if first.month() == 12 {
            NaiveDate::from_ymd_opt(first.year() + 1, 1, 1)
        } else {
            NaiveDate::from_ymd_opt(first.year(), first.month() + 1, 1)
        }
        .ok_or(CoreError::InvalidInput)?;
        let mut days: BTreeMap<NaiveDate, CalendarDay> = first
            .iter_days()
            .take((next - first).num_days() as usize)
            .map(|day| {
                (
                    day,
                    CalendarDay {
                        day: day.to_string(),
                        totals: ActivityTotals::empty(),
                        sports: vec![],
                        entries: vec![],
                    },
                )
            })
            .collect();
        let db = self.lock()?;
        self.require_journal(&db, utc_ms)?;
        // Conservative UTC candidate window covers fixed offsets and IANA time zones.
        // The actual day is always decided in the session's persisted timezone below.
        let lower = first
            .and_hms_opt(0, 0, 0)
            .unwrap()
            .and_utc()
            .timestamp_millis()
            - 86_400_000;
        let upper = next
            .and_hms_opt(0, 0, 0)
            .unwrap()
            .and_utc()
            .timestamp_millis()
            + 86_400_000;
        let mut statement = db.prepare("SELECT checkpoint FROM activities WHERE user_id=?1 AND saved=1 AND started_utc_ms>=?2 AND started_utc_ms<?3 ORDER BY started_utc_ms,id")?;
        let rows = statement.query_map(params![self.user_id, lower, upper], |row| {
            row.get::<_, String>(0)
        })?;
        let mut totals = ActivityTotals::empty();
        for row in rows {
            let activity = serde_json::from_str::<State>(&row?)?.snapshot;
            if sport.is_some_and(|value| value != activity.sport) {
                continue;
            }
            let Some(day) = days.get_mut(&local_day(&activity)?) else {
                continue;
            };
            let media = self.media_in_session(&db, &activity.session_id)?;
            let selected: Option<String> = db
                .query_row(
                    "SELECT cover_id FROM journal_notes WHERE session_id=?1",
                    [&activity.session_id],
                    |row| row.get(0),
                )
                .optional()?
                .flatten();
            let cover_media_id = selected
                .filter(|id| media.iter().any(|item| &item.id == id))
                .or_else(|| {
                    media
                        .iter()
                        .find(|item| item.kind == MediaKind::Photo)
                        .or_else(|| media.first())
                        .map(|item| item.id.clone())
                });
            totals.add(&activity)?;
            day.totals.add(&activity)?;
            if !day.sports.contains(&activity.sport) {
                day.sports.push(activity.sport);
            }
            day.entries.push(CalendarEntry {
                activity,
                media,
                cover_media_id,
            });
        }
        Ok(CalendarMonth {
            month,
            totals,
            days: days.into_values().collect(),
        })
    }
}
