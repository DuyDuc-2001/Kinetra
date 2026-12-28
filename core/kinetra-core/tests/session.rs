use kinetra_core::*;

fn core() -> ActivityCore {
    ActivityCore::open(":memory:".into(), "owner".into()).unwrap()
}
fn start(c: &ActivityCore, sport: Sport) -> ActivitySnapshot {
    c.start(
        "session".into(),
        "start".into(),
        sport,
        1_800_000_000_000,
        0,
        "boot".into(),
        "Asia/Ho_Chi_Minh".into(),
    )
    .unwrap()
}
fn sample(seq: i64, mono: i64, meters: f64, speed: f64) -> LocationSample {
    LocationSample {
        device_id: "phone".into(),
        sequence: seq,
        mono_ms: mono,
        utc_ms: 1_800_000_000_000 + mono,
        latitude: 0.0,
        longitude: (meters / 6_371_000.0).to_degrees(),
        accuracy_m: 3.0,
        speed_mps: Some(speed),
        altitude_m: None,
        boot_id: "boot".into(),
    }
}
fn command(c: &ActivityCore, id: &str, kind: CommandKind, mono: i64) -> ActivitySnapshot {
    c.command(SessionCommand {
        session_id: "session".into(),
        command_id: id.into(),
        kind,
        mono_ms: mono,
        boot_id: "boot".into(),
    })
    .unwrap()
}

#[test]
fn replay_three_sports_is_repeatable_with_km_splits() {
    for (sport, speed) in [
        (Sport::Running, 3.0),
        (Sport::Walking, 1.5),
        (Sport::Cycling, 8.0),
    ] {
        let mut distances = vec![];
        for _ in 0..2 {
            let c = core();
            start(&c, sport);
            for i in 0..=1000 {
                c.ingest(
                    "session".into(),
                    sample(i, i * 1000, i as f64 * speed, speed),
                )
                .unwrap();
            }
            let s = command(&c, "finish", CommandKind::Finish, 1_000_000);
            assert!((s.distance_m - speed * 1000.0).abs() < 0.01);
            assert_eq!(s.moving_ms, 1_000_000);
            assert!(s.splits.len() >= speed.floor() as usize - 1);
            assert_eq!(s.phase, Phase::Saved);
            distances.push(s.distance_m);
        }
        assert_eq!(distances[0], distances[1]);
    }
}

#[test]
fn zero_distance_never_exposes_infinite_pace() {
    let c = core();
    let s = start(&c, Sport::Running);
    assert_eq!(s.pace_sec_per_km, None);
    let s = command(&c, "finish", CommandKind::Finish, 0);
    assert_eq!(s.pace_sec_per_km, None);
    assert!(s.estimated_kcal.is_finite());
}

#[test]
fn duplicate_start_finish_and_samples_are_idempotent() {
    let c = core();
    start(&c, Sport::Running);
    start(&c, Sport::Running);
    c.ingest("session".into(), sample(0, 0, 0.0, 3.0)).unwrap();
    let point = sample(1, 1000, 3.0, 3.0);
    let s = c.ingest("session".into(), point.clone()).unwrap();
    assert_eq!(
        s.distance_m,
        c.ingest("session".into(), point).unwrap().distance_m
    );
    command(&c, "finish", CommandKind::Finish, 1000);
    command(&c, "finish", CommandKind::Finish, 1000);
    assert_eq!(c.history().unwrap().len(), 1);
    assert_eq!(c.route_since("session".into(), 0).unwrap().points.len(), 2);
}

#[test]
fn manual_pause_does_not_auto_resume_or_bridge_route() {
    let c = core();
    start(&c, Sport::Running);
    c.ingest("session".into(), sample(0, 0, 0.0, 3.0)).unwrap();
    c.ingest("session".into(), sample(1, 1000, 3.0, 3.0))
        .unwrap();
    command(&c, "pause", CommandKind::Pause, 2000);
    for i in 2..10 {
        let s = c
            .ingest(
                "session".into(),
                sample(i, i * 1000 + 1000, i as f64 * 20.0, 3.0),
            )
            .unwrap();
        assert_eq!(s.phase, Phase::ManualPaused);
        assert!((s.distance_m - 3.0).abs() < 0.001);
    }
    command(&c, "resume", CommandKind::Resume, 11_000);
    c.ingest("session".into(), sample(10, 12_000, 300.0, 3.0))
        .unwrap();
    let s = c
        .ingest("session".into(), sample(11, 13_000, 303.0, 3.0))
        .unwrap();
    assert!((s.distance_m - 6.0).abs() < 0.001);
    let route = c.route_since("session".into(), 0).unwrap();
    assert_ne!(route.points[1].segment, route.points[2].segment);
}

#[test]
fn gps_gap_is_independent_of_manual_pause() {
    let c = core();
    start(&c, Sport::Walking);
    c.ingest("session".into(), sample(0, 0, 0.0, 1.0)).unwrap();
    command(&c, "pause", CommandKind::Pause, 1000);
    let s = c.tick("session".into(), 20_000, "boot".into()).unwrap();
    assert_eq!(s.gps_quality, GpsQuality::Lost);
    assert_eq!(s.phase, Phase::ManualPaused);
    let s = c
        .ingest("session".into(), sample(1, 21_000, 1000.0, 1.0))
        .unwrap();
    assert_eq!(s.phase, Phase::ManualPaused);
    assert_eq!(s.gps_quality, GpsQuality::Good);
    assert_eq!(s.distance_m, 0.0);
}

#[test]
fn gap_spike_and_bad_accuracy_do_not_add_distance() {
    let c = core();
    start(&c, Sport::Running);
    c.ingest("session".into(), sample(0, 0, 0.0, 3.0)).unwrap();
    c.ingest("session".into(), sample(1, 1000, 3.0, 3.0))
        .unwrap();
    let spike = c
        .ingest("session".into(), sample(2, 2000, 1000.0, 3.0))
        .unwrap();
    assert_eq!(spike.gps_quality, GpsQuality::Weak);
    let mut bad = sample(3, 3000, 2000.0, 3.0);
    bad.accuracy_m = 100.0;
    c.ingest("session".into(), bad).unwrap();
    c.ingest("session".into(), sample(4, 20_000, 4000.0, 3.0))
        .unwrap();
    let s = c
        .ingest("session".into(), sample(5, 21_000, 4003.0, 3.0))
        .unwrap();
    assert!((s.distance_m - 6.0).abs() < 0.001);
    assert_eq!(s.moving_ms, 2000);
}

#[test]
fn stationary_drift_never_pauses_recording() {
    let c = core();
    start(&c, Sport::Walking);
    for i in 0..=10 {
        c.ingest("session".into(), sample(i, i * 1000, (i % 2) as f64, 0.0))
            .unwrap();
    }
    let s = c.active_session().unwrap().unwrap();
    assert_eq!(s.phase, Phase::Recording);
    assert_eq!(s.distance_m, 0.0);
    let s = c
        .ingest("session".into(), sample(11, 11_000, 2.0, 1.0))
        .unwrap();
    assert_eq!(s.phase, Phase::Recording);
    assert!((s.distance_m - 2.0).abs() < 0.001);
}

#[test]
fn process_restart_and_reboot_restore_without_unobserved_time() {
    let dir = tempfile::tempdir().unwrap();
    let path = dir.path().join("activity.db").to_string_lossy().to_string();
    {
        let c = ActivityCore::open(path.clone(), "owner".into()).unwrap();
        start(&c, Sport::Running);
        c.ingest("session".into(), sample(0, 0, 0.0, 3.0)).unwrap();
        c.ingest("session".into(), sample(1, 1000, 3.0, 3.0))
            .unwrap();
    }
    let c = ActivityCore::open(path, "owner".into()).unwrap();
    let s = c.recover("session".into(), 10, "new-boot".into()).unwrap();
    assert_eq!(s.phase, Phase::ManualPaused);
    assert_eq!(s.elapsed_ms, 1000);
    assert!((s.distance_m - 3.0).abs() < 0.001);
    assert!(c.tick("session".into(), 100, "boot".into()).is_err());
}

#[test]
fn users_are_isolated_and_stale_commands_cannot_mutate_new_session() {
    let dir = tempfile::tempdir().unwrap();
    let path = dir.path().join("users.db").to_string_lossy().to_string();
    let a = ActivityCore::open(path.clone(), "owner".into()).unwrap();
    let b = ActivityCore::open(path, "other".into()).unwrap();
    start(&a, Sport::Running);
    assert!(b.active_session().unwrap().is_none());
    assert!(b.route_since("session".into(), 0).is_err());
    command(&a, "finish", CommandKind::Finish, 1000);
    a.start(
        "new".into(),
        "new-start".into(),
        Sport::Cycling,
        1_800_000_001_000,
        2000,
        "boot".into(),
        "UTC".into(),
    )
    .unwrap();
    assert!(a
        .command(SessionCommand {
            session_id: "session".into(),
            command_id: "stale".into(),
            kind: CommandKind::Pause,
            mono_ms: 3000,
            boot_id: "boot".into()
        })
        .is_err());
    assert_eq!(a.active_session().unwrap().unwrap().session_id, "new");
    assert!(b.history().unwrap().is_empty());
}

#[test]
fn only_one_active_session_and_discard_is_not_history() {
    let c = core();
    start(&c, Sport::Running);
    assert!(matches!(
        c.start(
            "other".into(),
            "start".into(),
            Sport::Walking,
            1,
            0,
            "boot".into(),
            "UTC".into()
        ),
        Err(CoreError::AlreadyActive)
    ));
    command(&c, "discard", CommandKind::Discard, 1000);
    assert!(c.active_session().unwrap().is_none());
    assert!(c.history().unwrap().is_empty());
}

#[test]
fn invalid_command_rolls_back_time_and_revision() {
    let c = core();
    let before = start(&c, Sport::Running);
    assert!(c
        .command(SessionCommand {
            session_id: "session".into(),
            command_id: "bad".into(),
            kind: CommandKind::Resume,
            mono_ms: 5000,
            boot_id: "boot".into()
        })
        .is_err());
    let after = c.active_session().unwrap().unwrap();
    assert_eq!(before.elapsed_ms, after.elapsed_ms);
    assert_eq!(before.revision, after.revision);
}

#[test]
fn delayed_fix_after_timer_tick_is_accepted_without_rewinding_time() {
    let c = core();
    start(&c, Sport::Running);
    c.ingest("session".into(), sample(0, 0, 0.0, 3.0)).unwrap();
    c.tick("session".into(), 1050, "boot".into()).unwrap();
    let s = c
        .ingest("session".into(), sample(1, 1000, 3.0, 3.0))
        .unwrap();
    assert!((s.distance_m - 3.0).abs() < 0.001);
    assert_eq!(s.elapsed_ms, 1050);
    command(&c, "pause", CommandKind::Pause, 2000);
    command(&c, "resume", CommandKind::Resume, 3000);
    let s = c
        .ingest("session".into(), sample(2, 2500, 20.0, 3.0))
        .unwrap();
    assert!((s.distance_m - 3.0).abs() < 0.001);
}

#[test]
fn missing_device_speed_suppresses_jitter_but_accumulates_walking() {
    let c = core();
    start(&c, Sport::Walking);
    for i in 0..=10 {
        let mut s = sample(i, i * 1000, (i % 2) as f64, 0.0);
        s.speed_mps = None;
        c.ingest("session".into(), s).unwrap();
    }
    assert_eq!(c.active_session().unwrap().unwrap().distance_m, 0.0);
    assert_eq!(c.active_session().unwrap().unwrap().phase, Phase::Recording);
    let d = core();
    start(&d, Sport::Walking);
    for i in 0..=100 {
        let mut s = sample(i, i * 1000, i as f64 * 1.5, 1.5);
        s.speed_mps = None;
        d.ingest("session".into(), s).unwrap();
    }
    assert!((d.active_session().unwrap().unwrap().distance_m - 150.0).abs() < 3.1);
}

#[test]
fn schema_migration_is_additive_and_future_versions_are_rejected() {
    let dir = tempfile::tempdir().unwrap();
    let path = dir
        .path()
        .join("migration.db")
        .to_string_lossy()
        .to_string();
    {
        let db = rusqlite::Connection::open(&path).unwrap();
        db.execute_batch("CREATE TABLE gps_points(id INTEGER PRIMARY KEY, session_id TEXT NOT NULL, point TEXT NOT NULL); PRAGMA user_version=1;").unwrap();
    }
    let c = ActivityCore::open(path.clone(), "owner".into()).unwrap();
    start(&c, Sport::Walking);
    c.ingest("session".into(), sample(0, 0, 0.0, 1.0)).unwrap();
    let db = rusqlite::Connection::open(&path).unwrap();
    let json: String = db
        .query_row("SELECT sample FROM gps_points LIMIT 1", [], |r| r.get(0))
        .unwrap();
    let raw: LocationSample = serde_json::from_str(&json).unwrap();
    assert_eq!(raw.accuracy_m, 3.0);
    assert_eq!(raw.utc_ms, 1_800_000_000_000);
    db.execute_batch("PRAGMA user_version=99").unwrap();
    assert!(ActivityCore::open(path, "owner".into()).is_err());
    let version: i64 = db
        .query_row("PRAGMA user_version", [], |r| r.get(0))
        .unwrap();
    assert_eq!(version, 99);
}

#[test]
fn manual_pause_freezes_active_clock_but_keeps_total_elapsed() {
    let c = core();
    start(&c, Sport::Running);
    let paused = command(&c, "pause", CommandKind::Pause, 2_000);
    assert_eq!(paused.active_ms, Some(2_000));
    let waiting = c.tick("session".into(), 10_000, "boot".into()).unwrap();
    assert_eq!(waiting.active_ms, Some(2_000));
    assert_eq!(waiting.elapsed_ms, 10_000);
    assert_eq!(waiting.phase, Phase::ManualPaused);
    command(&c, "resume", CommandKind::Resume, 15_000);
    let resumed = c.tick("session".into(), 18_000, "boot".into()).unwrap();
    assert_eq!(resumed.active_ms, Some(5_000));
    assert_eq!(resumed.elapsed_ms, 18_000);
}

#[test]
fn timer_does_not_infer_a_stop_from_a_stale_fix() {
    let c = core();
    start(&c, Sport::Walking);
    c.ingest("session".into(), sample(0, 0, 0.0, 0.0)).unwrap();
    let paused = c.tick("session".into(), 9_000, "boot".into()).unwrap();
    assert_eq!(paused.phase, Phase::Recording);
    assert_eq!(paused.active_ms, Some(9_000));
    let later = c.tick("session".into(), 10_000, "boot".into()).unwrap();
    assert_eq!(later.active_ms, Some(10_000));
    assert_eq!(later.elapsed_ms, 10_000);
}

#[test]
fn stationary_fixes_leave_a_single_marker_without_a_ghost_polyline() {
    let c = core();
    start(&c, Sport::Running);
    for i in 0..=60 {
        c.ingest("session".into(), sample(i, i * 1000, (i % 3) as f64, 0.0))
            .unwrap();
    }
    let s = c.active_session().unwrap().unwrap();
    assert_eq!(s.distance_m, 0.0);
    assert_eq!(s.moving_ms, 0);
    assert_eq!(s.estimated_kcal, 0.0);
    assert_eq!(s.active_ms, Some(60_000));
    assert_eq!(s.phase, Phase::Recording);
    assert_eq!(c.route_since("session".into(), 0).unwrap().points.len(), 1);
}

#[test]
fn resuming_movement_after_short_stationary_drift_starts_a_new_segment() {
    let c = core();
    start(&c, Sport::Running);
    for s in [
        sample(0, 0, 0.0, 3.0),
        sample(1, 1000, 3.0, 3.0),
        sample(2, 2000, 4.0, 0.0),
        sample(3, 3000, 2.0, 0.0),
        sample(4, 4000, 5.0, 3.0),
    ] {
        c.ingest("session".into(), s).unwrap();
    }
    let route = c.route_since("session".into(), 0).unwrap().points;
    assert_eq!(route.len(), 3);
    assert_ne!(route[1].segment, route[2].segment);
    assert!((c.active_session().unwrap().unwrap().distance_m - 6.0).abs() < 0.001);
}

#[test]
fn coarse_fix_is_not_labelled_good_and_legacy_active_time_is_unknown() {
    let dir = tempfile::tempdir().unwrap();
    let path = dir.path().join("legacy.db").to_string_lossy().to_string();
    let c = ActivityCore::open(path.clone(), "owner".into()).unwrap();
    start(&c, Sport::Walking);
    let mut fix = sample(0, 0, 0.0, 0.0);
    fix.accuracy_m = 30.0;
    assert_eq!(
        c.ingest("session".into(), fix).unwrap().gps_quality,
        GpsQuality::Weak
    );
    command(&c, "finish", CommandKind::Finish, 1000);
    let db = rusqlite::Connection::open(&path).unwrap();
    let json: String = db
        .query_row(
            "SELECT checkpoint FROM activities WHERE id='session'",
            [],
            |r| r.get(0),
        )
        .unwrap();
    let mut checkpoint: serde_json::Value = serde_json::from_str(&json).unwrap();
    checkpoint["snapshot"]
        .as_object_mut()
        .unwrap()
        .remove("active_ms");
    checkpoint
        .as_object_mut()
        .unwrap()
        .remove("route_break_pending");
    db.execute(
        "UPDATE activities SET checkpoint=?1 WHERE id='session'",
        [serde_json::to_string(&checkpoint).unwrap()],
    )
    .unwrap();
    let reopened = ActivityCore::open(path, "owner".into()).unwrap();
    assert_eq!(reopened.history().unwrap()[0].active_ms, None);
    assert_eq!(reopened.history().unwrap()[0].elapsed_ms, 1000);
}

#[test]
fn uncertain_or_sparse_fixes_do_not_auto_pause() {
    for case in 0..4 {
        let c = core();
        start(&c, Sport::Walking);
        for i in 0..=12 {
            let mut fix = sample(i, i * if case == 3 { 4_000 } else { 1_000 }, 0.0, 0.0);
            match case {
                0 => fix.accuracy_m = 20.0,
                1 => fix.speed_mps = None,
                2 => fix.speed_mps = Some(0.3),
                _ => {}
            }
            c.ingest("session".into(), fix).unwrap();
        }
        assert_eq!(c.active_session().unwrap().unwrap().phase, Phase::Recording);
    }
}

#[test]
fn gps_loss_bridges_two_trusted_endpoints_into_metrics_and_route() {
    let c = core();
    start(&c, Sport::Running);
    c.ingest("session".into(), sample(0, 0, 0.0, 3.0)).unwrap();
    c.ingest("session".into(), sample(1, 1000, 3.0, 3.0))
        .unwrap();
    let lost = c.tick("session".into(), 20_000, "boot".into()).unwrap();
    assert_eq!(lost.phase, Phase::Recording);
    assert_eq!(lost.gps_quality, GpsQuality::Lost);
    assert_eq!(lost.active_ms, Some(20_000));
    let mut weak = sample(2, 21_000, 100.0, 3.0);
    weak.accuracy_m = 25.0;
    let weak = c.ingest("session".into(), weak).unwrap();
    assert_eq!(weak.phase, Phase::Recording);
    assert_eq!(weak.gps_quality, GpsQuality::Weak);
    assert!((weak.distance_m - 3.0).abs() < 0.001);
    c.ingest("session".into(), sample(3, 22_000, 200.0, 3.0))
        .unwrap();
    let good = c
        .ingest("session".into(), sample(4, 23_000, 203.0, 3.0))
        .unwrap();
    assert_eq!(good.phase, Phase::Recording);
    assert_eq!(good.gps_quality, GpsQuality::Good);
    assert!((good.distance_m - 203.0).abs() < 0.001);
    assert_eq!(good.moving_ms, 23_000);
    assert_eq!(good.active_ms, Some(23_000));
    let route = c.route_since("session".into(), 0).unwrap().points;
    assert_eq!(route.len(), 4);
    assert!(route
        .windows(2)
        .all(|edge| edge[0].segment == edge[1].segment));
}

#[test]
fn movement_during_a_gap_rejoins_after_stationary_evidence() {
    let c = core();
    start(&c, Sport::Running);
    c.ingest("session".into(), sample(0, 0, 0.0, 3.0)).unwrap();
    c.ingest("session".into(), sample(1, 1_000, 3.0, 3.0)).unwrap();
    c.ingest("session".into(), sample(2, 2_000, 3.0, 0.0)).unwrap();
    c.tick("session".into(), 20_000, "boot".into()).unwrap();
    let bridged = c
        .ingest("session".into(), sample(3, 22_000, 103.0, 5.0))
        .unwrap();
    assert!((bridged.distance_m - 103.0).abs() < 0.001);
    assert_eq!(bridged.moving_ms, 21_000);
    let route = c.route_since("session".into(), 0).unwrap().points;
    assert_eq!(route.len(), 3);
    assert!(route
        .windows(2)
        .all(|edge| edge[0].segment == edge[1].segment));
}

#[test]
fn long_valid_gap_can_complete_multiple_splits_without_a_speed_spike() {
    let c = core();
    start(&c, Sport::Cycling);
    c.ingest("session".into(), sample(0, 0, 0.0, 20.0)).unwrap();
    c.ingest("session".into(), sample(1, 1_000, 20.0, 20.0)).unwrap();
    assert_eq!(
        c.tick("session".into(), 20_000, "boot".into())
            .unwrap()
            .gps_quality,
        GpsQuality::Lost
    );
    let bridged = c
        .ingest(
            "session".into(),
            sample(2, 101_000, 2_020.0, 20.0),
        )
        .unwrap();
    assert!((bridged.distance_m - 2_020.0).abs() < 0.001);
    assert_eq!(bridged.moving_ms, 101_000);
    assert!((bridged.speed_mps.unwrap() - 20.0).abs() < 0.001);
    assert_eq!(bridged.splits.len(), 2);
    assert_eq!(bridged.splits[0].index, 1);
    assert_eq!(bridged.splits[1].index, 2);
    let route = c.route_since("session".into(), 0).unwrap().points;
    assert_eq!(route.len(), 3);
    assert!(route
        .windows(2)
        .all(|edge| edge[0].segment == edge[1].segment));
}
