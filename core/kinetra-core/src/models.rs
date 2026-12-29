use serde::{Deserialize, Serialize};

#[derive(Clone, Copy, Debug, PartialEq, Serialize, Deserialize, uniffi::Enum)]
pub enum Sport {
    Running,
    Walking,
    Cycling,
}

impl Sport {
    pub fn max_speed(self) -> f64 {
        match self {
            Self::Running => 12.0,
            Self::Walking => 5.0,
            Self::Cycling => 35.0,
        }
    }
    pub fn kcal_per_km(self) -> f64 {
        // Reference-only estimate; no body measurements are collected.
        match self {
            Self::Running => 62.0,
            Self::Walking => 42.0,
            Self::Cycling => 25.0,
        }
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Serialize, Deserialize, uniffi::Enum)]
pub enum Phase {
    Recording,
    AutoPaused,
    ManualPaused,
    Saved,
    Discarded,
}

#[derive(Clone, Copy, Debug, PartialEq, Serialize, Deserialize, uniffi::Enum)]
pub enum GpsQuality {
    Acquiring,
    Good,
    Weak,
    Lost,
}

#[derive(Clone, Copy, Debug, PartialEq, Serialize, Deserialize, uniffi::Enum)]
pub enum CommandKind {
    Pause,
    Resume,
    Finish,
    Discard,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct SessionCommand {
    pub session_id: String,
    pub command_id: String,
    pub kind: CommandKind,
    pub mono_ms: i64,
    pub boot_id: String,
}

#[derive(Clone, Debug, Serialize, Deserialize, uniffi::Record)]
pub struct LocationSample {
    pub device_id: String,
    pub sequence: i64,
    pub mono_ms: i64,
    pub utc_ms: i64,
    pub latitude: f64,
    pub longitude: f64,
    pub accuracy_m: f64,
    pub speed_mps: Option<f64>,
    pub altitude_m: Option<f64>,
    pub boot_id: String,
}

#[derive(Clone, Debug, Serialize, Deserialize, uniffi::Record)]
pub struct RoutePoint {
    pub latitude: f64,
    pub longitude: f64,
    pub segment: i64,
    pub elapsed_ms: i64,
}

#[derive(Clone, Debug, Serialize, Deserialize, uniffi::Record)]
pub struct Split {
    pub index: i32,
    pub distance_m: f64,
    pub moving_ms: i64,
}

#[derive(Clone, Debug, Serialize, Deserialize, uniffi::Record)]
pub struct ActivitySnapshot {
    pub session_id: String,
    pub revision: i64,
    pub sport: Sport,
    pub phase: Phase,
    pub gps_quality: GpsQuality,
    pub started_utc_ms: i64,
    pub timezone_id: String,
    pub elapsed_ms: i64,
    // Legacy checkpoints lack this counter; do not invent their past paused time.
    #[serde(default)]
    pub active_ms: Option<i64>,
    pub moving_ms: i64,
    pub distance_m: f64,
    pub speed_mps: Option<f64>,
    pub pace_sec_per_km: Option<f64>,
    pub avg_speed_mps: Option<f64>,
    pub estimated_kcal: f64,
    pub splits: Vec<Split>,
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum CoreError {
    #[error("Journal access is required")]
    AccessDenied,
    #[error("Storage unavailable")]
    Storage,
    #[error("Invalid input")]
    InvalidInput,
    #[error("Another session is already active")]
    AlreadyActive,
    #[error("Session not found")]
    NotFound,
    #[error("Action is invalid for the current session")]
    InvalidTransition,
    #[error("Clock or boot changed; recovery is required")]
    ClockChanged,
}

impl From<rusqlite::Error> for CoreError {
    fn from(_: rusqlite::Error) -> Self {
        Self::Storage
    }
}
impl From<serde_json::Error> for CoreError {
    fn from(_: serde_json::Error) -> Self {
        Self::Storage
    }
}

#[derive(Clone, Copy, Debug, PartialEq, uniffi::Enum)]
pub enum MediaKind {
    Photo,
    Video,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct JournalAccess {
    pub trial_started_utc_ms: Option<i64>,
    pub trial_expires_utc_ms: Option<i64>,
    pub can_view_journal: bool,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct CaptureRequest {
    pub session_id: String,
    pub media_id: String,
    pub kind: MediaKind,
    pub utc_ms: i64,
    pub mono_ms: i64,
    pub boot_id: String,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct MediaItem {
    pub id: String,
    pub session_id: String,
    pub kind: MediaKind,
    pub captured_utc_ms: i64,
    pub distance_m: f64,
    pub latitude: Option<f64>,
    pub longitude: Option<f64>,
    pub duration_ms: Option<i64>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct JournalNote {
    pub note: String,
    pub cover_media_id: Option<String>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct NormalizedRoutePoint {
    pub x: f64,
    pub y: f64,
    pub segment: i64,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct ShareSnapshot {
    pub session_id: String,
    pub started_utc_ms: i64,
    pub timezone_id: String,
    pub local_day: String,
    pub sport: Sport,
    pub distance_m: f64,
    pub moving_ms: i64,
    pub pace_sec_per_km: Option<f64>,
    pub route: Vec<NormalizedRoutePoint>,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct RecapSnapshot {
    pub sessions: Vec<ShareSnapshot>,
    pub distance_m: f64,
    pub moving_ms: i64,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct StoryLayout {
    pub enabled: bool,
    pub center_x: f64,
    pub center_y: f64,
    pub scale: f64,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct RecapPosition {
    pub session_id: String,
    pub page: i32,
    pub center_x: f64,
    pub center_y: f64,
}

#[derive(Clone, Debug, uniffi::Record)]
pub struct ActivityTotals {
    pub workout_count: i32,
    pub distance_m: f64,
    pub moving_ms: i64,
    pub active_ms: Option<i64>,
    pub estimated_kcal: f64,
}
#[derive(Clone, Debug, uniffi::Record)]
pub struct DailyTotals {
    pub day: String,
    pub totals: ActivityTotals,
}
#[derive(Clone, Debug, uniffi::Record)]
pub struct SportTotals {
    pub sport: Sport,
    pub totals: ActivityTotals,
}
#[derive(Clone, Debug, uniffi::Record)]
pub struct DashboardSummary {
    pub from_day: String,
    pub to_day: String,
    pub totals: ActivityTotals,
    pub days: Vec<DailyTotals>,
    pub sports: Vec<SportTotals>,
}
#[derive(Clone, Debug, uniffi::Record)]
pub struct CalendarEntry {
    pub activity: ActivitySnapshot,
    pub media: Vec<MediaItem>,
    pub cover_media_id: Option<String>,
}
#[derive(Clone, Debug, uniffi::Record)]
pub struct CalendarDay {
    pub day: String,
    pub totals: ActivityTotals,
    pub sports: Vec<Sport>,
    pub entries: Vec<CalendarEntry>,
}
#[derive(Clone, Debug, uniffi::Record)]
pub struct CalendarMonth {
    pub month: String,
    pub totals: ActivityTotals,
    pub days: Vec<CalendarDay>,
}
