# User workflow preferences

- Only fix source code and record changes during the current review cycle.
- Do not build APKs, run Gradle assemble/package tasks, or start a new build to verify each fix. Wait until the user explicitly asks to build the accumulated changes together.
- Static checks and reading dependency/API documentation are allowed. Clearly mark changes that have not been compiled or tested.
- Preserve existing user changes and the original Kinetra plan/design resources.
- For every behavior change or bug fix, add useful debug events at the decision/error and relevant lifecycle boundaries. Debug builds must persist bounded logs in app-private, non-backed-up storage and offer a way to share them for diagnosis. Never log tokens, account identifiers, notes, coordinates, media content, or other private user data; release builds must not write diagnostic logs.

# Execution plan and acceptance

- Read `KINETRA_EXECUTION_PLAN.md` at the start of every work session. It is the single task backlog and acceptance checklist; use task IDs when reporting progress.
- Follow its dependency order and update status, evidence, missing checks, blockers and next task after each work session. New user instructions override the plan; record the scope change rather than silently diverging.
- Keep `Kinetra_Plan.md` and original HTML/assets intact. Use the execution plan to track implementation and the product plan/design to preserve intended behavior.
- Do not mark a task DONE from source changes, Kotlin parsing or host tests alone when its acceptance criteria require platform builds, real services or devices. Use CODE_READY/BLOCKED and identify the missing evidence.
- For shared Android/iOS/wearable work, prioritize versioned core/data/sync contracts, ownership, idempotency, offline recovery and account isolation before adding platform-specific features. Shared Rust does not itself imply data synchronization.

- Keep section 0 of `KINETRA_EXECUTION_PLAN.md` current: source progress is separate from final acceptance. Only tick a task when DONE; only declare RELEASE_READY when all release gates pass. Never silently defer iOS/wearable/sync or other mandatory tasks to make the checklist complete. Record user-approved release scope changes explicitly.
