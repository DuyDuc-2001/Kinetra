use kinetra_core::*;
const UTC: i64 = 1_800_000_000_000;
fn core() -> ActivityCore {
    ActivityCore::open(":memory:".into(), "owner".into()).unwrap()
}
fn start(c: &ActivityCore, id: &str, utc: i64, zone: &str) {
    c.start(
        id.into(),
        format!("start-{id}"),
        Sport::Cycling,
        utc,
        0,
        "boot".into(),
        zone.into(),
    )
    .unwrap();
}
fn finish(c: &ActivityCore, id: &str, mono: i64) {
    c.command(SessionCommand {
        session_id: id.into(),
        command_id: format!("finish-{id}"),
        kind: CommandKind::Finish,
        mono_ms: mono,
        boot_id: "boot".into(),
    })
    .unwrap();
}
#[test]
fn story_uses_the_whole_saved_session_and_moving_time_for_cycling_pace() {
    let c = core();
    start(&c, "ride", UTC, "Asia/Ho_Chi_Minh");
    c.reserve_media(CaptureRequest {
        session_id: "ride".into(),
        media_id: "photo".into(),
        kind: MediaKind::Photo,
        utc_ms: UTC,
        mono_ms: 0,
        boot_id: "boot".into(),
    })
    .unwrap();
    c.complete_media("photo".into(), None).unwrap();
    for i in 0..=100 {
        c.ingest(
            "ride".into(),
            LocationSample {
                device_id: "phone".into(),
                sequence: i,
                mono_ms: i * 1000,
                utc_ms: UTC + i * 1000,
                latitude: 0.0,
                longitude: (i as f64 * 3.0 / 6_371_000.0).to_degrees(),
                accuracy_m: 3.0,
                speed_mps: Some(3.0),
                altitude_m: None,
                boot_id: "boot".into(),
            },
        )
        .unwrap();
    }
    finish(&c, "ride", 101_000);
    assert_eq!(
        c.authorized_media("photo".into(), UTC + 101_000)
            .unwrap()
            .distance_m,
        0.0
    );
    let story = c
        .share_snapshot("ride".into(), false, UTC + 101_000)
        .unwrap();
    assert!((story.distance_m - 300.0).abs() < 0.001);
    assert_eq!(story.moving_ms, 100_000);
    assert!((story.pace_sec_per_km.unwrap() - 1000.0 / 3.0).abs() < 0.001);
    assert_eq!(story.sport, Sport::Cycling);
    assert!(!story.route.is_empty());
}
#[test]
fn recap_groups_each_session_by_its_recorded_timezone_and_deduplicates_ids() {
    let c = core();
    let instant = chrono::DateTime::parse_from_rfc3339("2026-12-31T18:30:00Z")
        .unwrap()
        .timestamp_millis();
    start(&c, "vietnam", instant, "Asia/Ho_Chi_Minh");
    finish(&c, "vietnam", 1000);
    start(&c, "utc", instant, "UTC");
    finish(&c, "utc", 1000);
    let snapshot = c
        .recap_snapshot(
            "2026-12-28".into(),
            "2027-01-03".into(),
            vec!["vietnam".into(), "utc".into(), "utc".into()],
            true,
            instant + 1000,
        )
        .unwrap();
    assert_eq!(snapshot.sessions.len(), 2);
    assert_eq!(
        snapshot
            .sessions
            .iter()
            .find(|s| s.session_id == "vietnam")
            .unwrap()
            .local_day,
        "2027-01-01"
    );
    assert_eq!(
        snapshot
            .sessions
            .iter()
            .find(|s| s.session_id == "utc")
            .unwrap()
            .local_day,
        "2026-12-31"
    );
    assert!(c
        .recap_snapshot(
            "2026-12-31".into(),
            "2026-12-31".into(),
            vec!["vietnam".into()],
            true,
            instant + 1000
        )
        .is_err());
}
#[test]
fn story_layout_is_per_media_and_aspect_and_rejects_invalid_geometry() {
    let c = core();
    start(&c, "s", UTC, "UTC");
    c.reserve_media(CaptureRequest {
        session_id: "s".into(),
        media_id: "p".into(),
        kind: MediaKind::Photo,
        utc_ms: UTC,
        mono_ms: 0,
        boot_id: "boot".into(),
    })
    .unwrap();
    c.complete_media("p".into(), None).unwrap();
    finish(&c, "s", 1000);
    c.save_story_layout(
        "p".into(),
        "9:16".into(),
        StoryLayout {
            enabled: true,
            center_x: 0.4,
            center_y: 0.6,
            scale: 1.3,
        },
        UTC + 1000,
    )
    .unwrap();
    assert_eq!(
        c.story_layout("p".into(), "9:16".into(), UTC + 1000)
            .unwrap()
            .scale,
        1.3
    );
    assert!(
        !c.story_layout("p".into(), "1:1".into(), UTC + 1000)
            .unwrap()
            .enabled
    );
    assert!(c
        .save_story_layout(
            "p".into(),
            "9:16".into(),
            StoryLayout {
                enabled: true,
                center_x: f64::NAN,
                center_y: 0.5,
                scale: 1.0
            },
            UTC + 1000
        )
        .is_err());
}
#[test]
fn export_gates_recheck_expiry_and_do_not_expose_active_sessions() {
    let c = core();
    start(&c, "s", UTC, "UTC");
    assert!(c.share_snapshot("s".into(), false, UTC).is_err());
    finish(&c, "s", 1000);
    assert!(matches!(
        c.share_snapshot("s".into(), false, UTC + 259_200_000),
        Err(CoreError::AccessDenied)
    ));
    assert!(c
        .recap_snapshot(
            "2026-01-01".into(),
            "2026-12-31".into(),
            vec!["s".into()],
            false,
            UTC + 259_200_000
        )
        .is_err());
}
#[test]
fn resetting_recap_positions_removes_saved_placements() {
    let c = core();
    start(&c, "s", UTC, "UTC");
    finish(&c, "s", 1000);
    c.save_recap_positions(
        "week/4:5".into(),
        vec![RecapPosition {
            session_id: "s".into(),
            page: 0,
            center_x: 0.5,
            center_y: 0.5,
        }],
        UTC + 1000,
    )
    .unwrap();
    assert_eq!(
        c.recap_positions("week/4:5".into(), UTC + 1000)
            .unwrap()
            .len(),
        1
    );
    c.save_recap_positions("week/4:5".into(), vec![], UTC + 1000)
        .unwrap();
    assert!(c
        .recap_positions("week/4:5".into(), UTC + 1000)
        .unwrap()
        .is_empty());
}
