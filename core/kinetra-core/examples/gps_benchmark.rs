//! Host baseline only; includes SQLite WAL/FULL transactions, not Android/FFI cost.
use kinetra_core::*;
use std::{env, fs, time::Instant};

fn main() -> Result<(), Box<dyn std::error::Error>> {
    let fixture = env::args()
        .nth(1)
        .ok_or("usage: gps_benchmark fixture.json")?;
    let samples: Vec<LocationSample> = serde_json::from_str(&fs::read_to_string(fixture)?)?;
    let first = samples.first().ok_or("empty fixture")?;
    let last = samples.last().unwrap();
    let temp = tempfile::tempdir()?;
    let core = ActivityCore::open(
        temp.path().join("benchmark.db").to_string_lossy().into(),
        "bench".into(),
    )?;
    let mut times = Vec::new();
    for n in 0..20 {
        let id = format!("bench-{n}");
        core.start(
            id.clone(),
            "start".into(),
            Sport::Running,
            first.utc_ms,
            first.mono_ms,
            first.boot_id.clone(),
            "UTC".into(),
        )?;
        for sample in &samples {
            let start = Instant::now();
            core.ingest(id.clone(), sample.clone())?;
            times.push(start.elapsed().as_secs_f64() * 1000.0);
        }
        core.command(SessionCommand {
            session_id: id,
            command_id: "finish".into(),
            kind: CommandKind::Finish,
            mono_ms: last.mono_ms,
            boot_id: last.boot_id.clone(),
        })?;
    }
    times.sort_by(f64::total_cmp);
    println!(
        "host_linux release SQLite_WAL_FULL samples={} p50_ms={:.3} p95_ms={:.3} max_ms={:.3}",
        times.len(),
        times[times.len() / 2],
        times[times.len() * 95 / 100],
        times.last().unwrap()
    );
    Ok(())
}
