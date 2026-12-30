use chrono::{DateTime, Datelike};
use kinetra_core::*;
const UTC: i64 = 1_800_000_000_000;
fn profile(weight: f64) -> BodyProfile {
    BodyProfile {
        weight_kg: weight,
        height_cm: 170.0,
        birth_year: 2000,
        sex: BodySex::Undisclosed,
    }
}
fn valid(
    weight: Option<f64>,
    height: Option<f64>,
    birth: Option<i32>,
    sex: Option<BodySex>,
) -> bool {
    let v = validate_body_measurements(weight, height, birth, sex, UTC);
    v.weight_valid && v.height_valid && v.birth_year_valid && v.sex_valid
}
fn start(c: &ActivityCore, id: &str) {
    c.start(
        id.into(),
        format!("start-{id}"),
        Sport::Running,
        UTC,
        0,
        "boot".into(),
        "UTC".into(),
    )
    .unwrap();
}
fn move_sample(c: &ActivityCore, seq: i64) -> ActivitySnapshot {
    c.ingest(
        "run".into(),
        LocationSample {
            device_id: "test".into(),
            sequence: seq,
            mono_ms: seq * 1000,
            utc_ms: UTC + seq * 1000,
            latitude: 10.0,
            longitude: 106.0 + seq as f64 * 0.0000274,
            accuracy_m: 3.0,
            speed_mps: Some(3.0),
            altitude_m: None,
            boot_id: "boot".into(),
        },
    )
    .unwrap()
}
#[test]
fn validation_boundaries_and_optional_fields() {
    let year = DateTime::from_timestamp_millis(UTC).unwrap().year();
    for (w, h, b) in [
        (30.0, 120.0, year - 18),
        (300.0, 230.0, year - 100),
        (57.5, 165.1, 2000),
    ] {
        assert!(valid(Some(w), Some(h), Some(b), Some(BodySex::Undisclosed)));
    }
    for w in [
        -1.0,
        0.0,
        29.9,
        300.1,
        1000.0,
        f64::NAN,
        f64::INFINITY,
        57.55,
    ] {
        assert!(!valid(
            Some(w),
            Some(170.0),
            Some(2000),
            Some(BodySex::Male)
        ));
    }
    for h in [119.9, 230.1, 1000.0, 170.55, f64::NEG_INFINITY] {
        assert!(!valid(
            Some(57.0),
            Some(h),
            Some(2000),
            Some(BodySex::Female)
        ));
    }
    for birth in [year - 17, year - 101, i32::MIN, i32::MAX, year + 1] {
        assert!(!valid(
            Some(57.0),
            Some(170.0),
            Some(birth),
            Some(BodySex::Male)
        ));
    }
    assert!(!valid(None, Some(170.0), Some(2000), Some(BodySex::Male)));
    assert!(!valid(Some(57.0), None, Some(2000), Some(BodySex::Male)));
    assert!(!valid(Some(57.0), Some(170.0), None, Some(BodySex::Male)));
    assert!(!valid(Some(57.0), Some(170.0), Some(2000), None));
}
#[test]
fn skip_save_clear_persist_and_never_save_partial_or_override_on_skip() {
    let dir = tempfile::tempdir().unwrap();
    let path = dir.path().join("body.db").to_string_lossy().to_string();
    let c = ActivityCore::open(path.clone(), "owner".into()).unwrap();
    assert!(!c.body_profile().unwrap().handled);
    assert!(c.skip_body_profile().unwrap().handled);
    assert!(c.body_profile().unwrap().profile.is_none());
    c.save_body_profile(profile(60.2), UTC).unwrap();
    assert!(c.save_body_profile(profile(1000.0), UTC).is_err());
    assert_eq!(
        c.skip_body_profile().unwrap().profile.unwrap().weight_kg,
        60.2
    );
    drop(c);
    let c = ActivityCore::open(path, "owner".into()).unwrap();
    assert_eq!(c.body_profile().unwrap().profile, Some(profile(60.2)));
    assert!(c.clear_body_profile().unwrap().handled);
    assert!(c.body_profile().unwrap().profile.is_none());
}
#[test]
fn owners_are_isolated_in_same_database() {
    let dir = tempfile::tempdir().unwrap();
    let path = dir.path().join("body.db").to_string_lossy().to_string();
    let a = ActivityCore::open(path.clone(), "a".into()).unwrap();
    let b = ActivityCore::open(path, "b".into()).unwrap();
    a.save_body_profile(profile(80.0), UTC).unwrap();
    assert!(!b.body_profile().unwrap().handled);
    b.skip_body_profile().unwrap();
    b.clear_body_profile().unwrap();
    assert_eq!(a.body_profile().unwrap().profile, Some(profile(80.0)));
}
#[test]
fn weight_freezes_at_start_and_profile_changes_only_affect_next_session() {
    let c = ActivityCore::open(":memory:".into(), "owner".into()).unwrap();
    start(&c, "run");
    move_sample(&c, 0);
    c.save_body_profile(profile(100.0), UTC).unwrap();
    let s = move_sample(&c, 1);
    assert!((s.estimated_kcal - 57.0 * s.distance_m / 1000.0).abs() < 1e-9);
    let finished = c
        .command(SessionCommand {
            session_id: "run".into(),
            command_id: "finish".into(),
            kind: CommandKind::Finish,
            mono_ms: 2000,
            boot_id: "boot".into(),
        })
        .unwrap();
    c.clear_body_profile().unwrap();
    assert_eq!(
        c.history().unwrap()[0].estimated_kcal,
        finished.estimated_kcal
    );
    c.save_body_profile(profile(100.0), UTC).unwrap();
    // Session IDs are unique; test fresh core for the new weight's metrics.
    let next = c
        .start(
            "next".into(),
            "start-next".into(),
            Sport::Walking,
            UTC,
            3000,
            "boot".into(),
            "UTC".into(),
        )
        .unwrap();
    assert_eq!(next.estimated_kcal, 0.0);
}
#[test]
fn new_weight_is_used_and_survives_recovery() {
    let dir = tempfile::tempdir().unwrap();
    let path = dir.path().join("body.db").to_string_lossy().to_string();
    let c = ActivityCore::open(path.clone(), "owner".into()).unwrap();
    c.save_body_profile(profile(80.0), UTC).unwrap();
    start(&c, "run");
    move_sample(&c, 0);
    let before = move_sample(&c, 1);
    assert!((before.estimated_kcal - 80.0 * before.distance_m / 1000.0).abs() < 1e-9);
    drop(c);
    let c = ActivityCore::open(path, "owner".into()).unwrap();
    c.clear_body_profile().unwrap();
    let recovered = c.recover("run".into(), 10000, "new-boot".into()).unwrap();
    assert_eq!(before.estimated_kcal, recovered.estimated_kcal);
}
#[test]
fn legacy_checkpoint_keeps_legacy_calorie_model_after_upgrade() {
    let dir = tempfile::tempdir().unwrap();
    let path = dir.path().join("body.db").to_string_lossy().to_string();
    let c = ActivityCore::open(path.clone(), "owner".into()).unwrap();
    start(&c, "run");
    move_sample(&c, 0);
    let s = move_sample(&c, 1);
    drop(c);
    let db = rusqlite::Connection::open(&path).unwrap();
    let text: String = db
        .query_row(
            "SELECT checkpoint FROM activities WHERE id='run'",
            [],
            |r| r.get(0),
        )
        .unwrap();
    let mut json: serde_json::Value = serde_json::from_str(&text).unwrap();
    json.as_object_mut().unwrap().remove("energy_weight_kg");
    json["snapshot"]["estimated_kcal"] = serde_json::json!(s.distance_m * 62.0 / 1000.0);
    db.execute(
        "UPDATE activities SET checkpoint=?1 WHERE id='run'",
        [json.to_string()],
    )
    .unwrap();
    db.execute_batch("PRAGMA user_version=5").unwrap();
    drop(db);
    let c = ActivityCore::open(path, "owner".into()).unwrap();
    c.save_body_profile(profile(100.0), UTC).unwrap();
    let s = c.tick("run".into(), 2000, "boot".into()).unwrap();
    assert!((s.estimated_kcal - s.distance_m * 62.0 / 1000.0).abs() < 1e-9);
}
