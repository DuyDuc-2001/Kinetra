use kinetra_core::*;

const UTC: i64 = 1_800_000_000_000;
const HOURS_72: i64 = 259_200_000;
fn core() -> ActivityCore {
    ActivityCore::open(":memory:".into(), "owner".into()).unwrap()
}
fn start(c: &ActivityCore, id: &str, utc: i64, mono: i64) {
    c.start(
        id.into(),
        format!("start-{id}"),
        Sport::Running,
        utc,
        mono,
        "boot".into(),
        "Asia/Ho_Chi_Minh".into(),
    )
    .unwrap();
}
fn command(c: &ActivityCore, id: &str, kind: CommandKind, mono: i64) {
    c.command(SessionCommand {
        session_id: id.into(),
        command_id: format!("{kind:?}-{id}"),
        kind,
        mono_ms: mono,
        boot_id: "boot".into(),
    })
    .unwrap();
}
fn request(session: &str, media: &str, kind: MediaKind, utc: i64, mono: i64) -> CaptureRequest {
    CaptureRequest {
        session_id: session.into(),
        media_id: media.into(),
        kind,
        utc_ms: utc,
        mono_ms: mono,
        boot_id: "boot".into(),
    }
}
fn location(seq: i64, mono: i64, accuracy: f64) -> LocationSample {
    LocationSample {
        device_id: "phone".into(),
        sequence: seq,
        mono_ms: mono,
        utc_ms: UTC + mono,
        latitude: 10.0,
        longitude: 106.0,
        accuracy_m: accuracy,
        speed_mps: Some(0.0),
        altitude_m: None,
        boot_id: "boot".into(),
    }
}

#[test]
fn two_sessions_keep_their_own_media_and_cover() {
    let c = core();
    start(&c, "morning", UTC, 0);
    c.reserve_media(request("morning", "photo-a", MediaKind::Photo, UTC, 0))
        .unwrap();
    c.complete_media("photo-a".into(), None).unwrap();
    command(&c, "morning", CommandKind::Finish, 1000);
    start(&c, "evening", UTC + 2000, 2000);
    c.reserve_media(request(
        "evening",
        "photo-b",
        MediaKind::Photo,
        UTC + 2000,
        2000,
    ))
    .unwrap();
    c.complete_media("photo-b".into(), None).unwrap();
    command(&c, "evening", CommandKind::Finish, 3000);
    assert_eq!(
        c.session_media("morning".into(), UTC + 3000).unwrap()[0].id,
        "photo-a"
    );
    assert_eq!(
        c.session_media("evening".into(), UTC + 3000).unwrap()[0].id,
        "photo-b"
    );
    assert!(c
        .set_cover("morning".into(), "photo-b".into(), UTC + 3000)
        .is_err());
    c.set_cover("morning".into(), "photo-a".into(), UTC + 3000)
        .unwrap();
    c.update_journal_note("morning".into(), "Buổi sáng".into(), UTC + 3000)
        .unwrap();
    let note = c.journal_note("morning".into(), UTC + 3000).unwrap();
    assert_eq!(note.cover_media_id.as_deref(), Some("photo-a"));
    assert_eq!(note.note, "Buổi sáng");
}

#[test]
fn media_location_requires_a_recent_good_fix() {
    let c = core();
    start(&c, "s", UTC, 0);
    let missing = c
        .reserve_media(request("s", "missing", MediaKind::Photo, UTC, 0))
        .unwrap();
    assert!(missing.latitude.is_none());
    c.ingest("s".into(), location(1, 1000, 3.0)).unwrap();
    let good = c
        .reserve_media(request("s", "good", MediaKind::Photo, UTC + 2000, 2000))
        .unwrap();
    assert_eq!(good.latitude, Some(10.0));
    let stale = c
        .reserve_media(request("s", "stale", MediaKind::Photo, UTC + 7000, 7000))
        .unwrap();
    assert!(stale.latitude.is_none());
    c.ingest("s".into(), location(2, 8000, 25.0)).unwrap();
    let weak = c
        .reserve_media(request("s", "weak", MediaKind::Photo, UTC + 8000, 8000))
        .unwrap();
    assert!(weak.longitude.is_none());
    assert_eq!(c.active_session().unwrap().unwrap().phase, Phase::Recording);
}

#[test]
fn reserved_video_can_finalize_after_finish_but_new_capture_cannot() {
    let c = core();
    start(&c, "s", UTC, 0);
    c.reserve_media(request("s", "video", MediaKind::Video, UTC, 0))
        .unwrap();
    command(&c, "s", CommandKind::Finish, 1000);
    assert!(c
        .reserve_media(request("s", "late", MediaKind::Photo, UTC + 2000, 2000))
        .is_err());
    assert!(c.complete_media("video".into(), Some(0)).is_err());
    c.complete_media("video".into(), Some(8000)).unwrap();
    c.complete_media("video".into(), Some(8000)).unwrap();
    assert!(c.complete_media("video".into(), Some(9000)).is_err());
    assert!(c.set_cover("s".into(), "video".into(), UTC + 2000).is_err());
    assert_eq!(
        c.session_media("s".into(), UTC + 2000).unwrap()[0].duration_ms,
        Some(8000)
    );
}

#[test]
fn pending_capture_is_hidden_and_can_be_cleaned_after_interruption() {
    let c = core();
    start(&c, "s", UTC, 0);
    c.reserve_media(request("s", "pending", MediaKind::Photo, UTC, 0))
        .unwrap();
    assert!(c.session_media("s".into(), UTC).unwrap().is_empty());
    assert_eq!(c.pending_media_ids().unwrap(), vec!["pending"]);
    c.abandon_media("pending".into()).unwrap();
    assert!(c.pending_media_ids().unwrap().is_empty());
    assert!(c.complete_media("pending".into(), None).is_err());
}

#[test]
fn discarded_session_media_is_not_viewable_or_finalizable() {
    let c = core();
    start(&c, "s", UTC, 0);
    c.reserve_media(request("s", "pending", MediaKind::Photo, UTC, 0))
        .unwrap();
    command(&c, "s", CommandKind::Discard, 1000);
    assert_eq!(c.discarded_media_ids("s".into()).unwrap(), vec!["pending"]);
    assert!(c.complete_media("pending".into(), None).is_err());
    assert!(c.session_media("s".into(), UTC + 1000).is_err());
}

#[test]
fn trial_boundary_locks_journal_but_grandfathers_current_capture() {
    let c = core();
    assert!(!c.journal_access(UTC).unwrap().can_view_journal);
    start(&c, "s", UTC, 0);
    assert!(
        c.journal_access(UTC + HOURS_72 - 1)
            .unwrap()
            .can_view_journal
    );
    assert!(!c.journal_access(UTC + HOURS_72).unwrap().can_view_journal);
    assert!(c.can_capture("s".into(), UTC + HOURS_72).unwrap());
    c.reserve_media(request(
        "s",
        "after-expiry",
        MediaKind::Photo,
        UTC + HOURS_72,
        HOURS_72,
    ))
    .unwrap();
    c.complete_media("after-expiry".into(), None).unwrap();
    assert!(matches!(
        c.authorized_media("after-expiry".into(), UTC + HOURS_72),
        Err(CoreError::AccessDenied)
    ));
    command(&c, "s", CommandKind::Finish, HOURS_72);
    // Rolling the wall clock back does not start a fresh local trial or grant a new session.
    start(&c, "next", UTC, HOURS_72 + 1000);
    assert!(!c.can_capture("next".into(), UTC).unwrap());
    assert!(c.journal_history(UTC).is_err());
    assert_eq!(c.history().unwrap().len(), 1); // Basic history stays free.
}

#[test]
fn another_user_cannot_read_media_or_reserve_for_a_foreign_session() {
    let dir = tempfile::tempdir().unwrap();
    let path = dir.path().join("media.db").to_string_lossy().to_string();
    let a = ActivityCore::open(path.clone(), "a".into()).unwrap();
    let b = ActivityCore::open(path.clone(), "b".into()).unwrap();
    start(&a, "a-session", UTC, 0);
    start(&b, "b-session", UTC, 0);
    a.reserve_media(request("a-session", "photo", MediaKind::Photo, UTC, 0))
        .unwrap();
    a.complete_media("photo".into(), None).unwrap();
    assert!(b.authorized_media("photo".into(), UTC).is_err());
    assert!(b
        .reserve_media(request("a-session", "intruder", MediaKind::Photo, UTC, 0))
        .is_err());
    assert!(b.complete_media("photo".into(), None).is_err());
    assert!(b
        .delete_active_media("a-session".into(), "photo".into())
        .is_err());
    assert!(b
        .delete_active_media("b-session".into(), "photo".into())
        .is_err());
    assert_eq!(a.session_media("a-session".into(), UTC).unwrap().len(), 1);
    command(&a, "a-session", CommandKind::Finish, 1000);
    drop(a);
    let reopened = ActivityCore::open(path, "a".into()).unwrap();
    assert_eq!(
        reopened
            .session_media("a-session".into(), UTC + 1000)
            .unwrap()[0]
            .id,
        "photo"
    );
}

#[test]
fn media_ids_cannot_be_file_paths() {
    let c = core();
    start(&c, "s", UTC, 0);
    for id in ["../photo", "a/b", "", "file:photo"] {
        assert!(matches!(
            c.reserve_media(request("s", id, MediaKind::Photo, UTC, 0)),
            Err(CoreError::InvalidInput)
        ));
    }
}

#[test]
fn verified_membership_has_a_bounded_lease_without_starting_trial() {
    let c = core();
    assert!(!c.journal_access(UTC).unwrap().can_view_journal);
    c.apply_verified_membership(UTC + 60_000, UTC).unwrap();
    let access = c.journal_access(UTC).unwrap();
    assert!(access.can_view_journal);
    assert!(access.trial_started_utc_ms.is_none());
    assert!(!c.journal_access(UTC + 60_000).unwrap().can_view_journal);
    // Rolling back the wall clock cannot resurrect an expired cached grant.
    assert!(!c.journal_access(UTC).unwrap().can_view_journal);
    assert!(c.apply_verified_membership(UTC + 86_400_001, UTC).is_err());
}

#[test]
fn verified_membership_revokes_access_and_ignores_older_responses() {
    let c = core();
    c.apply_verified_membership(UTC + 60_000, UTC).unwrap();
    c.apply_verified_membership(0, UTC + 1000).unwrap();
    c.apply_verified_membership(UTC + 60_000, UTC).unwrap();
    assert!(!c.journal_access(UTC + 1000).unwrap().can_view_journal);
}

#[test]
fn membership_expiry_keeps_current_capture_grant_but_not_the_next_workout() {
    let c = core();
    start(&c, "trial", UTC, 0);
    command(&c, "trial", CommandKind::Finish, 1000);
    let after_trial = UTC + HOURS_72;
    c.apply_verified_membership(after_trial + 1000, after_trial)
        .unwrap();
    start(&c, "paid", after_trial, 2000);
    assert!(c.can_capture("paid".into(), after_trial + 2000).unwrap());
    command(&c, "paid", CommandKind::Finish, 3000);
    start(&c, "free", after_trial + 2000, 4000);
    assert!(!c.can_capture("free".into(), after_trial + 2000).unwrap());
}

#[test]
fn verified_trial_overrides_fresh_local_trial_and_cannot_be_extended() {
    let c = core();
    start(&c, "new-install", UTC, 0);
    c.apply_verified_trial(UTC - HOURS_72, UTC, UTC).unwrap();
    assert!(!c.journal_access(UTC).unwrap().can_view_journal);
    c.apply_verified_trial(UTC, UTC + HOURS_72, UTC + 1000)
        .unwrap();
    assert!(!c.journal_access(UTC + 1000).unwrap().can_view_journal);
    assert_eq!(
        c.journal_access(UTC).unwrap().trial_started_utc_ms,
        Some(UTC - HOURS_72)
    );
}
#[test]
fn verified_trial_before_any_local_workout_restores_existing_account_trial() {
    let c = core();
    c.apply_verified_trial(UTC - 1000, UTC - 1000 + HOURS_72, UTC)
        .unwrap();
    assert!(c.journal_access(UTC).unwrap().can_view_journal);
    assert!(c
        .apply_verified_trial(UTC + 1000, UTC + 1000 + HOURS_72, UTC)
        .is_err());
    assert!(c.apply_verified_trial(UTC, UTC + 1000, UTC).is_err());
}

#[test]
fn delete_ready_moment_during_recording_and_pause_preserves_workout() {
    let c = core();
    start(&c, "live", UTC, 0);
    for (id, kind) in [("photo", MediaKind::Photo), ("video", MediaKind::Video)] {
        c.reserve_media(request("live", id, kind.clone(), UTC, 0))
            .unwrap();
        c.complete_media(
            id.into(),
            if kind == MediaKind::Video {
                Some(1000)
            } else {
                None
            },
        )
        .unwrap();
    }
    c.delete_active_media("live".into(), "photo".into())
        .unwrap();
    assert!(c
        .journal_note("live".into(), UTC)
        .unwrap()
        .cover_media_id
        .is_none());
    assert_eq!(c.session_media("live".into(), UTC).unwrap().len(), 1);
    assert!(c.authorized_media("photo".into(), UTC).is_err());
    command(&c, "live", CommandKind::Pause, 1000);
    c.delete_active_media("live".into(), "video".into())
        .unwrap();
    assert!(c.session_media("live".into(), UTC).unwrap().is_empty());
    command(&c, "live", CommandKind::Resume, 2000);
    command(&c, "live", CommandKind::Finish, 3000);
    assert_eq!(c.history().unwrap().len(), 1);
}

#[test]
fn delete_active_moment_rejects_saved_session_and_pending_capture() {
    let c = core();
    start(&c, "live", UTC, 0);
    c.reserve_media(request("live", "pending", MediaKind::Photo, UTC, 0))
        .unwrap();
    assert!(c
        .delete_active_media("live".into(), "pending".into())
        .is_err());
    c.complete_media("pending".into(), None).unwrap();
    command(&c, "live", CommandKind::Finish, 1000);
    assert!(c
        .delete_active_media("live".into(), "pending".into())
        .is_err());
    assert_eq!(c.session_media("live".into(), UTC).unwrap().len(), 1);
    start(&c, "next", UTC + 2000, 2000);
    assert!(c
        .delete_active_media("next".into(), "pending".into())
        .is_err());
    assert_eq!(c.session_media("live".into(), UTC).unwrap().len(), 1);
}
