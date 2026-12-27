# data — adapters behind the domain ports

## Map
- `persistance/` — grade scales, rubrics, classes and preferences on the device.
- `network/` — Ktor clients for remote grade scales, cloud sync and public shares; the signal that a network is back.
- `authFirebase/` — anonymous Firebase ID token for that client and the teacher's account (email/password; Google on Android, web and desktop); on desktop also the stored, encrypted session.
- `diagnostics/` — Sentry setup (no-op on web).

## Shared rules
- Adapters implement interfaces from `core/domain` and expose a Koin module; `composeApp` is the only consumer.
- They do not depend on each other through Gradle, except `persistance/*` on `persistance/wasmjs-storage`, and in tests only `persistance/db` (`jvmTest`) on `network`, to run the sync engine with the real transport against the database emulator (#118). `network` gets its token through a domain port that `authFirebase` implements.
- No Compose or Molecule dependencies.
- The folder name is spelled `persistance` (not "persistence"); keep it.
