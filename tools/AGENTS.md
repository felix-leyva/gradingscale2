# tools — development and test tools

## Map
- `preview-renderer/` — test-only JVM renderer that writes composables to PNG, used from `jvmTest`.
- `fake-sync/` — the sync server in memory, for tests of the transport and the engine (all targets).
- `tutorial-videos/` — Python scripts that record the tutorial videos on an emulator (not a Gradle module).

Shell helpers around it are in `/scripts`. Nothing here ships in the app.
