# GPS/location source review — 30/12/2026

Evidence report for **T14** in [the single execution plan](../KINETRA_EXECUTION_PLAN.md). This is source work, not Android/device acceptance. No Gradle build, APK, install, deployment, real-account configuration or store change was performed.

## Source behavior

- Setup and the foreground tracking service use the same Android adapter implementation, `WorkoutLocationSource`. Setup stops before countdown/Start; `WorkoutGpsOwnership` prevents it restarting while the tracking service owns the session. The map owns no location subscription.
- Prefer Google Play services Fused Location Provider, high accuracy, desired interval 1,000 ms, minimum interval 500 ms, no batching, no initial historical fix, no initial wait for a more accurate fix. These are requests, not delivery guarantees. No map API key or Firebase configuration is needed by this adapter.
- If Play services is missing/unavailable, registration fails, or no usable new fused fix arrives for 12 seconds, invalidate that request generation and request system GNSS instead. Pending task completion removes its old callback again so a late registration cannot publish into a new request/session. This requires real SDK verification, including physical unregistration timing.
- Retry when system location/precise permission is restored. If both sources remain silent, GNSS may retry fusion after 30 seconds of silence with a 60-second cooldown from the last fused attempt. Missing/disabled providers are retried with a 15-second backoff. Permission and master-location checks run each second while enabled. Preview checks run only while its screen is resumed; recording stays in the existing foreground location service.
- A callback must have accuracy, valid finite coordinates, accuracy in (0, 1,000] m, monotonic age 0–15 seconds and a sequence newer than the last delivered fix. Provider changes do not reset this watermark; a new source lifecycle does. No raw coordinates or provider exception strings are logged.
- Missing location/permission is an inline warning. The source never issues Pause/Resume/Finish and never waits for Internet, map tiles, login or billing. Android can still limit/terminate services; this source does not promise immunity to OS restrictions or hardware signal loss.

## Display and measurement boundaries

`ActivityRepository.liveFix` is a transient display position. The original unanimated sample still goes to Rust for all route/distance/speed/split decisions; the existing ≤10 m route accuracy threshold and stationary/spike/gap policies are unchanged. A coarse fix can update the position/uncertainty ring while the accepted workout route waits for accuracy. No schema or wire protocol changed.

The map updates its live marker separately from route geometry. It interpolates between received coordinates over 700 ms, along the short longitude arc, and follows the position without refitting the whole route. Small sub-uncertainty jitter uses a display anchor capped at 2 m; movement accumulates against that anchor. Camera follow stops on a user gesture and returns through recenter. Marker animation stops when the map pauses or is destroyed.

There is no extrapolation during signal loss, inferred road snapping or animation across a >5-second fix gap / >100 m jump. The last actual position remains visible; a fix older than 15 seconds turns grey. The halo reflects reported accuracy at current map scale, with UI bounds of 16–200 px. Setup shows quality/accuracy; live retains core GPS warnings and separate permission/provider warnings. Tween/held coordinates never enter core ingestion, SQLite, history snapshots or share/recap routes.

Route pagination no longer replaces the route list when a batch is empty. A timer-only or rejected/weak fix therefore does not rebuild the entire line geometry. Initial route overview remains available when no live position exists; saved/history views continue using stored previews.

## Verification performed

- **12 JVM policy tests passed**, compiled/run directly in `/tmp` using cached Kotlin compiler and JUnit, without Gradle or Android packaging: the existing 3 setup quality/age tests; 4 delivery-gate tests for duplicate/out-of-order/future/stale/malformed/weak samples and lifecycle reset; 5 display tests for short movement, outages, teleports, antimeridian, stale state and stationary-anchor accumulation. This does not execute Android callbacks, Google Play services, Compose, MapLibre or foreground services.
- **23 Rust session tests passed**: `cargo test --manifest-path core/Cargo.toml -p kinetra-core --test session --locked --offline`. Includes manual pause, no automatic pause, stationary drift, bad accuracy/spikes, GPS gap recovery and session isolation. Rust metrics code was not changed.
- Kotlin PSI syntax scan: **75 files, 0 parse errors**. This is not Android compilation/type resolution.
- Cached MapLibre 13.8.1 bytecode inspected for `easeCamera(CameraUpdate, int)`, `cancelTransitions`, projection meters-per-pixel, camera builder and style layer access. Google API documentation checked for request settings and task-based continuous updates. Android dependency graph has not been resolved for the new Location dependency.
- Source dependency inventory, third-party notices and VI/EN privacy drafts updated. These remain drafts/development inventory, not release clearance.

## Required Android evidence, still missing

After an explicitly requested build, test real GMS and non-GMS devices, a hung/failed request and late completion after stop, setup → Start → live ownership, cancellation/back navigation, precise/approximate/deny/revoke/restore, device location off/on, airplane mode without tiles, weak/coarse fixes, recovery after a long gap, manual pause/resume, screen off/background, theme change and pan/recenter.

Record device/OS/source SHA/build, callback arrival/age/accuracy/provider diagnostics without retaining raw private routes by default, accepted versus rejected fixes, route error on the same reference course, UI frame time and battery consumption. Any trace collection requires consent and private handling. Tune based on this evidence; host tests cannot establish Google Maps-equivalent smoothness or reliability. T14 remains IN_PROGRESS.

API references: [FLP continuous updates](https://developers.google.com/android/reference/com/google/android/gms/location/FusedLocationProviderClient), [LocationRequest.Builder](https://developers.google.com/android/reference/com/google/android/gms/location/LocationRequest.Builder), [dependency and availability checks](https://developers.google.com/android/guides/setup), [system LocationManager](https://developer.android.com/reference/android/location/LocationManager).
