use crate::*;
use chrono::{DateTime, Datelike};
use serde::{Deserialize, Serialize};

#[derive(Clone, Copy, Debug, PartialEq, Serialize, Deserialize, uniffi::Enum)]
pub enum BodySex {
    Male,
    Female,
    Undisclosed,
}

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize, uniffi::Record)]
pub struct BodyProfile {
    pub weight_kg: f64,
    pub height_cm: f64,
    pub birth_year: i32,
    pub sex: BodySex,
}
#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct BodyProfileStatus {
    pub handled: bool,
    pub profile: Option<BodyProfile>,
}
#[derive(Clone, Debug, uniffi::Record)]
pub struct BodyValidation {
    pub weight_valid: bool,
    pub height_valid: bool,
    pub birth_year_valid: bool,
    pub sex_valid: bool,
}
impl BodyValidation {
    pub fn valid(&self) -> bool {
        self.weight_valid && self.height_valid && self.birth_year_valid && self.sex_valid
    }
}
fn decimal_in_range(value: Option<f64>, min: f64, max: f64) -> bool {
    value.is_some_and(|v| {
        v.is_finite() && (min..=max).contains(&v) && (v * 10.0 - (v * 10.0).round()).abs() < 1e-7
    })
}
#[uniffi::export]
pub fn validate_body_measurements(
    weight_kg: Option<f64>,
    height_cm: Option<f64>,
    birth_year: Option<i32>,
    sex: Option<BodySex>,
    utc_ms: i64,
) -> BodyValidation {
    let year = DateTime::from_timestamp_millis(utc_ms)
        .filter(|_| utc_ms >= 0)
        .map(|date| date.year());
    BodyValidation {
        weight_valid: decimal_in_range(weight_kg, 30.0, 300.0),
        height_valid: decimal_in_range(height_cm, 120.0, 230.0),
        birth_year_valid: year.zip(birth_year).is_some_and(|(now, birth)| {
            now.checked_sub(birth)
                .is_some_and(|age| (18..=100).contains(&age))
        }),
        sex_valid: sex.is_some(),
    }
}
pub(crate) fn migrate(db: &Connection) -> Result<(), CoreError> {
    db.execute_batch(
        "CREATE TABLE IF NOT EXISTS body_profiles (user_id TEXT PRIMARY KEY, profile TEXT);",
    )?;
    Ok(())
}
impl ActivityCore {
    pub(crate) fn body_from_db(&self, db: &Connection) -> Result<BodyProfileStatus, CoreError> {
        let row: Option<Option<String>> = db
            .query_row(
                "SELECT profile FROM body_profiles WHERE user_id=?1",
                [&self.user_id],
                |r| r.get(0),
            )
            .optional()?;
        let handled = row.is_some();
        let profile = row
            .flatten()
            .map(|json| serde_json::from_str(&json))
            .transpose()?;
        Ok(BodyProfileStatus { handled, profile })
    }
}
#[uniffi::export]
impl ActivityCore {
    pub fn body_profile(&self) -> Result<BodyProfileStatus, CoreError> {
        {
            let db = self.lock()?;
            self.body_from_db(&db)
        }
    }
    pub fn save_body_profile(
        &self,
        profile: BodyProfile,
        utc_ms: i64,
    ) -> Result<BodyProfileStatus, CoreError> {
        let v = validate_body_measurements(
            Some(profile.weight_kg),
            Some(profile.height_cm),
            Some(profile.birth_year),
            Some(profile.sex),
            utc_ms,
        );
        if !v.valid() {
            return Err(CoreError::InvalidInput);
        }
        let db = self.lock()?;
        db.execute("INSERT INTO body_profiles VALUES(?1,?2) ON CONFLICT(user_id) DO UPDATE SET profile=excluded.profile", params![self.user_id, serde_json::to_string(&profile)?])?;
        self.body_from_db(&db)
    }
    /// Skip never overwrites an existing completed profile with a partial draft.
    pub fn skip_body_profile(&self) -> Result<BodyProfileStatus, CoreError> {
        let db = self.lock()?;
        db.execute(
            "INSERT OR IGNORE INTO body_profiles VALUES(?1,NULL)",
            [&self.user_id],
        )?;
        self.body_from_db(&db)
    }
    pub fn clear_body_profile(&self) -> Result<BodyProfileStatus, CoreError> {
        let db = self.lock()?;
        db.execute("INSERT INTO body_profiles VALUES(?1,NULL) ON CONFLICT(user_id) DO UPDATE SET profile=NULL", [&self.user_id])?;
        self.body_from_db(&db)
    }
}

/// Active energy (above resting). Flat-ground ACSM distance costs for walking/running;
/// cycling uses a continuous interpolation of outdoor MET references vs average moving speed.
/// Never includes manual pause or GPS waiting time. Weight is frozen in each new checkpoint.
pub(crate) fn active_kcal(weight: f64, sport: Sport, distance_m: f64, moving_ms: i64) -> f64 {
    if !weight.is_finite()
        || !(30.0..=300.0).contains(&weight)
        || !distance_m.is_finite()
        || distance_m <= 0.0
    {
        return 0.0;
    }
    match sport {
        Sport::Running => weight * distance_m / 1000.0,
        Sport::Walking => 0.5 * weight * distance_m / 1000.0,
        Sport::Cycling => {
            if moving_ms <= 0 {
                return 0.0;
            }
            let speed = distance_m * 3600.0 / moving_ms as f64;
            let points = [
                (0.0, 1.0),
                (8.9, 3.5),
                (15.0, 4.0),
                (17.7, 6.8),
                (20.9, 8.0),
                (24.1, 10.0),
                (28.2, 12.0),
                (32.2, 16.8),
            ];
            let met = points
                .windows(2)
                .find(|p| speed <= p[1].0)
                .map(|p| p[0].1 + (p[1].1 - p[0].1) * (speed - p[0].0) / (p[1].0 - p[0].0))
                .unwrap_or(16.8);
            (met - 1.0).max(0.0) * 3.5 * weight / 200.0 * moving_ms as f64 / 60_000.0
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn active_energy_reference_values_and_invalids() {
        assert_eq!(active_kcal(57.0, Sport::Running, 5000.0, 1800000), 285.0);
        assert_eq!(active_kcal(57.0, Sport::Walking, 5000.0, 3600000), 142.5);
        assert_eq!(active_kcal(1000.0, Sport::Running, 5000.0, 1800000), 0.0);
        assert_eq!(active_kcal(57.0, Sport::Cycling, 0.0, 3600000), 0.0);
        assert_eq!(active_kcal(57.0, Sport::Cycling, 5000.0, 0), 0.0);
        assert!(active_kcal(57.0, Sport::Cycling, 20000.0, 3600000) > 300.0);
        assert_eq!(active_kcal(f64::NAN, Sport::Walking, 1000.0, 3600000), 0.0);
    }
    #[test]
    fn cycling_interpolation_is_continuous_at_reference_speeds() {
        for speed in [8.9, 15.0, 17.7, 20.9, 24.1, 28.2, 32.2] {
            let before = active_kcal(57.0, Sport::Cycling, (speed - 0.00001) * 1000.0, 3600000);
            let after = active_kcal(57.0, Sport::Cycling, (speed + 0.00001) * 1000.0, 3600000);
            assert!((after - before).abs() < 0.01);
        }
    }
}
