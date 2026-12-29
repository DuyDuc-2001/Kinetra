use kinetra_core::*;
fn utc(value: &str) -> i64 {
    chrono::DateTime::parse_from_rfc3339(value)
        .unwrap()
        .timestamp_millis()
}
fn activity(id: &str, timestamp: &str, zone: &str, sport: Sport) -> ActivitySnapshot {
    ActivitySnapshot {
        session_id: id.into(),
        revision: 1,
        sport,
        phase: Phase::Saved,
        gps_quality: GpsQuality::Good,
        started_utc_ms: utc(timestamp),
        timezone_id: zone.into(),
        elapsed_ms: 120_000,
        active_ms: Some(90_000),
        moving_ms: 60_000,
        distance_m: 1000.0,
        speed_mps: None,
        pace_sec_per_km: Some(60.0),
        avg_speed_mps: None,
        estimated_kcal: 42.0,
        splits: vec![],
    }
}
fn save(core: &ActivityCore, id: &str, timestamp: i64, zone: &str, sport: Sport, media: bool) {
    core.start(
        id.into(),
        format!("start-{id}"),
        sport,
        timestamp,
        0,
        "boot".into(),
        zone.into(),
    )
    .unwrap();
    if media {
        core.reserve_media(CaptureRequest {
            session_id: id.into(),
            media_id: format!("photo-{id}"),
            kind: MediaKind::Photo,
            utc_ms: timestamp,
            mono_ms: 0,
            boot_id: "boot".into(),
        })
        .unwrap();
        core.complete_media(format!("photo-{id}"), None).unwrap();
    }
    core.command(SessionCommand {
        session_id: id.into(),
        command_id: format!("finish-{id}"),
        kind: CommandKind::Finish,
        mono_ms: 60_000,
        boot_id: "boot".into(),
    })
    .unwrap();
}
#[test]
fn rolling_week_boundaries_and_all_time_sport_totals_are_distinct() {
    let mut items = vec![
        activity("old", "2026-12-21T12:00:00Z", "UTC", Sport::Running),
        activity("first", "2026-12-22T00:00:00Z", "UTC", Sport::Walking),
        activity("today", "2026-12-28T23:59:59Z", "UTC", Sport::Cycling),
        activity("future", "2026-12-29T00:00:00Z", "UTC", Sport::Running),
    ];
    let mut unfinished = items[0].clone();
    unfinished.phase = Phase::Recording;
    items.push(unfinished);
    let summary = summarize_dashboard(items, "2026-12-28".into()).unwrap();
    assert_eq!(summary.from_day, "2026-12-22");
    assert_eq!(summary.days.len(), 7);
    assert_eq!(summary.totals.workout_count, 2);
    assert_eq!(summary.totals.distance_m, 2000.0);
    assert_eq!(summary.totals.moving_ms, 120_000);
    assert_eq!(summary.days[0].totals.workout_count, 1);
    assert_eq!(summary.days[6].totals.workout_count, 1);
    assert_eq!(summary.sports[0].totals.workout_count, 2);
}
#[test]
fn session_timezone_decides_day_across_year_boundary() {
    let summary = summarize_dashboard(
        vec![
            activity("east", "2026-12-31T12:30:00Z", "UTC+14:00", Sport::Running),
            activity("west", "2026-12-31T12:30:00Z", "-12:00", Sport::Walking),
        ],
        "2027-01-01".into(),
    )
    .unwrap();
    assert_eq!(summary.days[5].day, "2026-12-31");
    assert_eq!(summary.days[5].totals.workout_count, 1);
    assert_eq!(summary.days[6].totals.workout_count, 1);
}
#[test]
fn iana_dst_is_shared_with_recap_day_rules() {
    let summary = summarize_dashboard(
        vec![activity(
            "dst",
            "2026-03-09T04:30:00Z",
            "America/New_York",
            Sport::Running,
        )],
        "2026-03-09".into(),
    )
    .unwrap();
    assert_eq!(summary.days[6].totals.workout_count, 1);
}
#[test]
fn legacy_unknown_active_time_propagates_without_erasing_moving_time() {
    let mut legacy = activity("legacy", "2026-12-28T00:00:00Z", "UTC", Sport::Running);
    legacy.active_ms = None;
    let summary = summarize_dashboard(vec![legacy], "2026-12-28".into()).unwrap();
    assert_eq!(summary.totals.active_ms, None);
    assert_eq!(summary.totals.moving_ms, 60_000);
    assert_eq!(summary.days[0].totals.active_ms, Some(0));
}
#[test]
fn empty_history_has_seven_zero_days_and_three_sports() {
    let summary = summarize_dashboard(vec![], "2024-03-01".into()).unwrap();
    assert_eq!(summary.from_day, "2024-02-24");
    assert_eq!(summary.days[5].day, "2024-02-29");
    assert_eq!(summary.sports.len(), 3);
    assert_eq!(summary.totals.workout_count, 0);
    assert_eq!(summary.totals.active_ms, Some(0));
}
#[test]
fn invalid_dates_zones_metrics_and_overflow_are_rejected() {
    for day in ["2026-02-30", "2026-1-01", "1899-12-31", "10000-01-01"] {
        assert!(summarize_dashboard(vec![], day.into()).is_err());
    }
    let mut bad = activity(
        "bad",
        "2026-12-28T00:00:00Z",
        "invalid-zone",
        Sport::Running,
    );
    assert!(summarize_dashboard(vec![bad.clone()], "2026-12-28".into()).is_err());
    bad.timezone_id = "UTC".into();
    bad.distance_m = f64::NAN;
    assert!(summarize_dashboard(vec![bad.clone()], "2026-12-28".into()).is_err());
    bad.distance_m = 1.0;
    bad.active_ms = Some(i64::MAX);
    assert!(summarize_dashboard(vec![bad.clone(), bad], "2026-12-28".into()).is_err());
}
#[test]
fn calendar_filters_by_saved_timezone_and_sport_and_includes_empty_days() {
    let core = ActivityCore::open(":memory:".into(), "owner".into()).unwrap();
    let stamp = utc("2026-01-31T18:00:00Z");
    save(
        &core,
        "feb",
        stamp,
        "Asia/Ho_Chi_Minh",
        Sport::Walking,
        true,
    );
    save(&core, "jan", stamp, "UTC", Sport::Running, true);
    let month = core
        .calendar_month("2026-02".into(), None, stamp + 1000)
        .unwrap();
    assert_eq!(month.days.len(), 28);
    assert_eq!(month.totals.workout_count, 1);
    assert_eq!(month.days[0].entries[0].activity.session_id, "feb");
    assert_eq!(
        month.days[0].entries[0].cover_media_id.as_deref(),
        Some("photo-feb")
    );
    assert!(month.days[1].entries.is_empty());
    assert_eq!(
        core.calendar_month("2026-02".into(), Some(Sport::Running), stamp + 1000)
            .unwrap()
            .totals
            .workout_count,
        0
    );
}
#[test]
fn calendar_uses_deterministic_entry_order_and_saved_cover() {
    let core = ActivityCore::open(":memory:".into(), "owner".into()).unwrap();
    let stamp = utc("2026-02-01T08:00:00Z");
    save(&core, "z", stamp, "UTC", Sport::Running, true);
    save(&core, "a", stamp, "UTC", Sport::Walking, true);
    core.set_cover("a".into(), "photo-a".into(), stamp + 1000)
        .unwrap();
    let month = core
        .calendar_month("2026-02".into(), None, stamp + 1000)
        .unwrap();
    assert_eq!(
        month.days[0]
            .entries
            .iter()
            .map(|e| e.activity.session_id.as_str())
            .collect::<Vec<_>>(),
        vec!["a", "z"]
    );
    assert_eq!(month.days[0].sports, vec![Sport::Walking, Sport::Running]);
    assert_eq!(month.totals.active_ms, Some(120_000));
}
#[test]
fn calendar_cover_falls_back_to_photo_before_video_and_ignores_pending_media() {
    let core = ActivityCore::open(":memory:".into(), "owner".into()).unwrap();
    let stamp = utc("2026-02-01T08:00:00Z");
    core.start(
        "s".into(),
        "start-s".into(),
        Sport::Running,
        stamp,
        0,
        "boot".into(),
        "UTC".into(),
    )
    .unwrap();
    for (id, kind) in [
        ("video", MediaKind::Video),
        ("photo", MediaKind::Photo),
        ("pending", MediaKind::Photo),
    ] {
        core.reserve_media(CaptureRequest {
            session_id: "s".into(),
            media_id: id.into(),
            kind,
            utc_ms: stamp,
            mono_ms: 0,
            boot_id: "boot".into(),
        })
        .unwrap();
        if id != "pending" {
            core.complete_media(
                id.into(),
                if kind == MediaKind::Video {
                    Some(1000)
                } else {
                    None
                },
            )
            .unwrap();
        }
    }
    core.command(SessionCommand {
        session_id: "s".into(),
        command_id: "finish-s".into(),
        kind: CommandKind::Finish,
        mono_ms: 1000,
        boot_id: "boot".into(),
    })
    .unwrap();
    let month = core
        .calendar_month("2026-02".into(), None, stamp + 1000)
        .unwrap();
    assert_eq!(month.days[0].entries[0].media.len(), 2);
    assert_eq!(
        month.days[0].entries[0].cover_media_id.as_deref(),
        Some("photo")
    );
}
#[test]
fn calendar_requires_access_and_does_not_include_another_owner() {
    let file = tempfile::NamedTempFile::new().unwrap();
    let path = file.path().to_string_lossy().to_string();
    let owner = ActivityCore::open(path.clone(), "owner".into()).unwrap();
    let other = ActivityCore::open(path, "other".into()).unwrap();
    let stamp = utc("2026-02-01T08:00:00Z");
    save(&owner, "private", stamp, "UTC", Sport::Running, true);
    assert!(matches!(
        other.calendar_month("2026-02".into(), None, stamp),
        Err(CoreError::AccessDenied)
    ));
    other
        .apply_verified_membership(stamp + 60_000, stamp)
        .unwrap();
    assert_eq!(
        other
            .calendar_month("2026-02".into(), None, stamp)
            .unwrap()
            .totals
            .workout_count,
        0
    );
    assert_eq!(
        other
            .dashboard_summary("2026-02-01".into())
            .unwrap()
            .totals
            .workout_count,
        0
    );
    assert_eq!(
        owner
            .dashboard_summary("2026-02-01".into())
            .unwrap()
            .totals
            .workout_count,
        1
    );
    assert!(matches!(
        owner.calendar_month("2026-02".into(), None, stamp + 259_200_000),
        Err(CoreError::AccessDenied)
    ));
    // Basic statistics remain Free after the trial ends.
    assert_eq!(
        owner
            .dashboard_summary("2026-02-01".into())
            .unwrap()
            .totals
            .workout_count,
        1
    );
}
#[test]
fn calendar_validates_month_and_handles_leap_year() {
    let core = ActivityCore::open(":memory:".into(), "owner".into()).unwrap();
    let stamp = utc("2024-02-01T08:00:00Z");
    core.apply_verified_membership(stamp + 60_000, stamp)
        .unwrap();
    assert_eq!(
        core.calendar_month("2024-02".into(), None, stamp)
            .unwrap()
            .days
            .len(),
        29
    );
    for month in ["2026-13", "2026-2", "1899-01", "oops"] {
        assert!(core.calendar_month(month.into(), None, stamp).is_err());
    }
}
