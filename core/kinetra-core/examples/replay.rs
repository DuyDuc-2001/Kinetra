use kinetra_core::*;
use std::{env, fs};

fn main() -> Result<(), Box<dyn std::error::Error>> {
    let args: Vec<String> = env::args().collect();
    let fixture = args.get(1).ok_or("usage: replay fixture.json [database]")?;
    let samples: Vec<LocationSample> = serde_json::from_str(&fs::read_to_string(fixture)?)?;
    let core = ActivityCore::open(
        args.get(2).cloned().unwrap_or(":memory:".into()),
        "replay-user".into(),
    )?;
    let first = samples.first().ok_or("empty fixture")?;
    let id = format!("replay-{}", first.utc_ms);
    core.start(
        id.clone(),
        "start".into(),
        Sport::Running,
        first.utc_ms,
        first.mono_ms,
        first.boot_id.clone(),
        "Asia/Ho_Chi_Minh".into(),
    )?;
    for sample in &samples {
        core.ingest(id.clone(), sample.clone())?;
    }
    let last = samples.last().unwrap();
    let result = core.command(SessionCommand {
        session_id: id,
        command_id: "finish".into(),
        kind: CommandKind::Finish,
        mono_ms: last.mono_ms,
        boot_id: last.boot_id.clone(),
    })?;
    // No raw coordinates or media paths in diagnostic output.
    println!(
        "saved={:?} distance_m={:.2} elapsed_ms={} moving_ms={} splits={}",
        result.phase,
        result.distance_m,
        result.elapsed_ms,
        result.moving_ms,
        result.splits.len()
    );
    Ok(())
}
