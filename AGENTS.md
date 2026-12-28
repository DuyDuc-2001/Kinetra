# User workflow preferences

- Only fix source code and record changes during the current review cycle.
- Do not build APKs, run Gradle assemble/package tasks, or start a new build to verify each fix. Wait until the user explicitly asks to build the accumulated changes together.
- Static checks and reading dependency/API documentation are allowed. Clearly mark changes that have not been compiled or tested.
- Preserve existing user changes and the original Kinetra plan/design resources.
