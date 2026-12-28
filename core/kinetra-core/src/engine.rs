use crate::models::*;
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

pub const GPS_TIMEOUT_MS: i64 = 15_000;

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct State {
    pub snapshot: ActivitySnapshot,
    pub boot_id: String,
    pub last_tick_ms: i64,
    #[serde(default)]
    pub accept_after_ms: i64,
    pub anchor: Option<LocationSample>,
    pub last_fix_ms: Option<i64>,
    pub sequences: BTreeMap<String, i64>,
    pub segment: i64,
    pub stationary_since: Option<i64>,
    #[serde(default)]
    pub route_break_pending: bool,
    pub split_moving_ms: i64,
}

impl State {
    pub fn new(
        id: String,
        sport: Sport,
        utc: i64,
        mono: i64,
        boot: String,
        timezone: String,
    ) -> Self {
        Self {
            snapshot: ActivitySnapshot {
                session_id: id,
                revision: 1,
                sport,
                phase: Phase::Recording,
                gps_quality: GpsQuality::Acquiring,
                started_utc_ms: utc,
                timezone_id: timezone,
                elapsed_ms: 0,
                active_ms: Some(0),
                moving_ms: 0,
                distance_m: 0.0,
                speed_mps: None,
                pace_sec_per_km: None,
                avg_speed_mps: None,
                estimated_kcal: 0.0,
                splits: vec![],
            },
            boot_id: boot,
            last_tick_ms: mono,
            accept_after_ms: mono,
            anchor: None,
            last_fix_ms: None,
            sequences: BTreeMap::new(),
            segment: 0,
            stationary_since: None,
            route_break_pending: false,
            split_moving_ms: 0,
        }
    }

    pub fn active(&self) -> bool {
        matches!(
            self.snapshot.phase,
            Phase::Recording | Phase::AutoPaused | Phase::ManualPaused
        )
    }

    pub fn advance(&mut self, mono: i64, boot: &str) -> Result<(), CoreError> {
        if boot != self.boot_id || mono < self.last_tick_ms {
            return Err(CoreError::ClockChanged);
        }
        if !self.active() {
            return Ok(());
        }
        let gps_lost = self.last_fix_ms.is_some_and(|t| mono - t > GPS_TIMEOUT_MS);
        let auto_pause_at = if self.snapshot.phase == Phase::Recording && !gps_lost {
            self.stationary_since
                .map(|since| since.saturating_add(8_000))
                .filter(|deadline| mono >= *deadline)
        } else {
            None
        };
        if self.snapshot.phase == Phase::Recording {
            let recording_end = auto_pause_at.unwrap_or(mono);
            if let Some(active) = &mut self.snapshot.active_ms {
                *active += (recording_end - self.last_tick_ms).max(0);
            }
        }
        self.snapshot.elapsed_ms += mono - self.last_tick_ms;
        self.last_tick_ms = mono;
        if gps_lost {
            self.snapshot.gps_quality = GpsQuality::Lost;
            self.snapshot.speed_mps = None;
            self.break_route();
        } else if auto_pause_at.is_some() {
            // The UI timer can detect a stationary timeout even between GPS fixes.
            self.snapshot.phase = Phase::AutoPaused;
            self.snapshot.speed_mps = Some(0.0);
        }
        self.snapshot.revision += 1;
        self.refresh();
        Ok(())
    }

    pub fn recover(&mut self, mono: i64, boot: String) {
        // Never count an unobserved interval, including time across device reboot.
        if boot != self.boot_id {
            self.sequences.clear();
        }
        self.boot_id = boot;
        self.last_tick_ms = mono;
        self.accept_after_ms = mono;
        self.last_fix_ms = None;
        self.snapshot.phase = Phase::ManualPaused;
        self.snapshot.gps_quality = GpsQuality::Lost;
        self.snapshot.speed_mps = Some(0.0);
        self.snapshot.revision += 1;
        self.break_route();
        self.refresh();
    }

    pub fn command(&mut self, cmd: &SessionCommand) -> Result<(), CoreError> {
        if !self.active() {
            return Err(CoreError::InvalidTransition);
        }
        self.advance(cmd.mono_ms, &cmd.boot_id)?;
        self.snapshot.phase = match (self.snapshot.phase, cmd.kind) {
            (Phase::Recording | Phase::AutoPaused | Phase::ManualPaused, CommandKind::Pause) => {
                Phase::ManualPaused
            }
            (Phase::ManualPaused | Phase::AutoPaused, CommandKind::Resume) => Phase::Recording,
            (_, CommandKind::Finish) => Phase::Saved,
            (_, CommandKind::Discard) => Phase::Discarded,
            _ => return Err(CoreError::InvalidTransition),
        };
        self.break_route();
        self.accept_after_ms = cmd.mono_ms;
        self.snapshot.speed_mps = if self.snapshot.phase == Phase::Recording {
            None
        } else {
            Some(0.0)
        };
        self.snapshot.revision += 1;
        self.refresh();
        Ok(())
    }

    fn break_route(&mut self) {
        if self.anchor.take().is_some() {
            self.segment += 1;
        }
        self.stationary_since = None;
        self.route_break_pending = false;
    }

    pub fn sample(&mut self, sample: LocationSample) -> Result<Option<RoutePoint>, CoreError> {
        if !self.active() {
            return Err(CoreError::InvalidTransition);
        }
        if sample.device_id.is_empty() || sample.sequence < 0 {
            return Err(CoreError::InvalidInput);
        }
        if self
            .sequences
            .get(&sample.device_id)
            .is_some_and(|seq| sample.sequence <= *seq)
        {
            return Ok(None);
        }
        if sample.boot_id != self.boot_id {
            return Err(CoreError::ClockChanged);
        }
        // Platform callbacks can arrive just after a timer tick. Accept ordered fixes
        // within this recording segment, without rewinding the elapsed clock.
        if sample.mono_ms < self.accept_after_ms
            || self.last_fix_ms.is_some_and(|t| sample.mono_ms < t)
            || self.last_tick_ms - sample.mono_ms > GPS_TIMEOUT_MS
        {
            return Ok(None);
        }
        self.advance(sample.mono_ms.max(self.last_tick_ms), &sample.boot_id)?;
        self.sequences
            .insert(sample.device_id.clone(), sample.sequence);
        if !sample.latitude.is_finite()
            || !sample.longitude.is_finite()
            || sample.latitude.abs() > 90.0
            || sample.longitude.abs() > 180.0
            || !sample.accuracy_m.is_finite()
            || !(0.0..=35.0).contains(&sample.accuracy_m)
            || sample
                .speed_mps
                .is_some_and(|s| !s.is_finite() || s < 0.0 || s > self.snapshot.sport.max_speed())
        {
            self.snapshot.gps_quality = GpsQuality::Weak;
            self.snapshot.speed_mps = None;
            self.break_route();
            return Ok(None);
        }
        self.last_fix_ms = Some(sample.mono_ms);
        self.snapshot.gps_quality = if sample.accuracy_m <= 10.0 {
            GpsQuality::Good
        } else {
            GpsQuality::Weak
        };
        if self.snapshot.phase == Phase::ManualPaused {
            return Ok(None);
        }
        let first_fix = self.anchor.is_none();
        let mut edge = 0.0;
        let mut dt = 0;
        let mut speed = sample.speed_mps;
        let mut hold_anchor = false;
        if let Some(previous) = &self.anchor {
            dt = sample.mono_ms - previous.mono_ms;
            if dt <= 0 {
                return Ok(None);
            }
            if previous.device_id != sample.device_id || dt > GPS_TIMEOUT_MS {
                self.break_route();
                dt = 0;
            } else {
                edge = distance(
                    previous.latitude,
                    previous.longitude,
                    sample.latitude,
                    sample.longitude,
                );
                let implied = edge / (dt as f64 / 1000.0);
                if implied > self.snapshot.sport.max_speed() {
                    self.snapshot.gps_quality = GpsQuality::Weak;
                    self.snapshot.speed_mps = None;
                    self.break_route();
                    return Ok(None);
                }
                speed = speed.or(Some(implied));
                if sample.speed_mps.is_none()
                    && edge < ((previous.accuracy_m + sample.accuracy_m) / 2.0).clamp(2.0, 10.0)
                {
                    // Without Doppler speed, retain an uncertainty-sized position
                    // anchor. Small fixes must accumulate before becoming motion.
                    speed = Some(0.0);
                    hold_anchor = true;
                }
                // Device speed is useful for suppressing stationary GPS drift.
                if speed.unwrap_or(0.0) < 0.5 {
                    edge = 0.0;
                }
            }
        }
        let moving = speed.is_some_and(|s| s >= 0.5);
        if !moving && speed.is_some() {
            let since = *self.stationary_since.get_or_insert(sample.mono_ms);
            if sample.mono_ms - since >= 8_000 {
                self.snapshot.phase = Phase::AutoPaused;
            }
        } else if moving {
            self.stationary_since = None;
            if self.snapshot.phase == Phase::AutoPaused {
                self.snapshot.phase = Phase::Recording;
                self.segment += 1;
                self.route_break_pending = false;
                edge = 0.0;
                dt = 0;
            }
        } else {
            self.stationary_since = None;
        }
        if self.snapshot.phase == Phase::Recording && moving {
            let before = self.snapshot.distance_m;
            let moving_before = self.snapshot.moving_ms;
            self.snapshot.distance_m += edge;
            self.snapshot.moving_ms += dt;
            let next_boundary = (self.snapshot.splits.len() + 1) as f64 * 1000.0;
            if edge > 0.0 && self.snapshot.distance_m >= next_boundary {
                let fraction = (next_boundary - before) / edge;
                let at = moving_before + (dt as f64 * fraction).round() as i64;
                self.snapshot.splits.push(Split {
                    index: self.snapshot.splits.len() as i32 + 1,
                    distance_m: 1000.0,
                    moving_ms: at - self.split_moving_ms,
                });
                self.split_moving_ms = at;
            }
        }
        self.snapshot.speed_mps = if self.snapshot.phase == Phase::AutoPaused {
            Some(0.0)
        } else {
            speed
        };
        if !hold_anchor {
            self.anchor = Some(sample.clone());
        }
        self.refresh();
        if self.snapshot.phase == Phase::AutoPaused {
            return Ok(None);
        }
        // A valid fix is not necessarily movement. Keep a first-position marker,
        // but do not turn zero-distance stationary jitter into a polyline.
        if !moving && !first_fix {
            self.route_break_pending = true;
            return Ok(None);
        }
        if moving && self.route_break_pending {
            self.segment += 1;
            self.route_break_pending = false;
        }
        Ok(Some(RoutePoint {
            latitude: sample.latitude,
            longitude: sample.longitude,
            segment: self.segment,
            elapsed_ms: self.snapshot.elapsed_ms,
        }))
    }

    fn refresh(&mut self) {
        let s = &mut self.snapshot;
        s.avg_speed_mps = (s.moving_ms > 0).then(|| s.distance_m / (s.moving_ms as f64 / 1000.0));
        s.pace_sec_per_km =
            (s.distance_m > 0.0 && s.moving_ms > 0).then(|| s.moving_ms as f64 / s.distance_m);
        s.estimated_kcal = s.distance_m / 1000.0 * s.sport.kcal_per_km();
    }
}

pub fn distance(a_lat: f64, a_lon: f64, b_lat: f64, b_lon: f64) -> f64 {
    let dlat = (b_lat - a_lat).to_radians();
    let dlon = (b_lon - a_lon).to_radians();
    let h = (dlat / 2.0).sin().powi(2)
        + a_lat.to_radians().cos() * b_lat.to_radians().cos() * (dlon / 2.0).sin().powi(2);
    6_371_000.0 * 2.0 * h.sqrt().min(1.0).asin()
}
