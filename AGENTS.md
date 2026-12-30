# GradingScale2 — root

Kotlin Multiplatform app (Android, iOS, desktop JVM, web Wasm) for grade scales, grade calculators, rubrics, classes and evaluations. Data is stored on the device. `README.md` is for humans and lags behind the code; these `AGENTS.md` files are for agents.

## Reading order
Read this file, then every `AGENTS.md` on the path to the module you touch. A change that makes one of them wrong updates it in the same PR.

## Map
- `composeApp/` — app shell, navigation, Koin composition root; desktop, iOS and web entry points.
- `androidApp/` — thin Android application over `composeApp`.
- `iosApp/` — Xcode wrapper (not a Gradle module), described in `composeApp/AGENTS.md`.
- `core/` — domain, use cases, sync engine, presentation contracts, shared UI.
- `feature/` — one folder per feature, each split into `api` and `impl`.
- `data/` — adapters: persistence, network, auth, diagnostics.
- `firebase/` — Realtime Database security rules, their emulator tests and, in `review/`, the owner's scripts, for example for shares that wait for review and to restore one teacher from a backup (Node, not a Gradle module). A database whose name ends in `-test` or `-dev` counts as development, every other one as production: never name a production instance so (#374).
- `tools/` — test-only modules (JVM preview renderer, fake sync server) and the tutorial video scripts.
- `build-logic/` — convention plugins (targets and shared dependencies).
- `scripts/` — render and publish PR previews; see `scripts/README.md`.
- `design-web/` — separate npm package with a web copy of the design system; see `design-web/README.md`.
- `docker/` — web deployment; see `docker/DEPLOYMENT.md`.

## Dependency direction
- `composeApp` → `feature/*/{api,impl}`, `core/*`, `data/*`.
- `feature/<x>/impl` → `feature/<x>/api`, `core/domain`, `core/usecases/api`, `core/presentation`, `core/ui`. Never another feature, `core/usecases/impl` or `data`.
- `core/usecases/impl` and `data/*` → `core/domain` ports (`data/persistance/wasmjs-storage` depends on no project module).
- `core/sync` → `core/domain` only.
- `core/domain` depends on no project module.

## Rules shared by all modules
- Module scripts use the version catalog as `libs2` and as the generated `libs`; inside `build-logic` it is `libs`. See `build-logic/AGENTS.md`.
- `./gradlew ... ktlintCheck` exits 0 even with violations: read the output.
- Release switch (#225): version 2.0 ships without accounts, sync and sharing. `AccountFeatures` (`core/domain`) is off unless the build is run with `-Pgradingscale.accountFeatures=true` (development and QA, e.g. `./gradlew :androidApp:assembleDebug -Pgradingscale.accountFeatures=true`; sharing and sync also need `GRADINGSCALE_SHARED_URL`). Never set it in a release build or a committed file. A new screen, button, menu item or background work of these features checks `AccountFeatures` (for sharing: `SharingAvailability`, which includes it) and is tested with it off. The account screens are in every build but show only through `composeApp`'s `AccountHost`, the one place that asks the switch for them. The sync engine is in every build too, but is made only by `composeApp`'s `SyncModule`, which asks the switch first; without it the app gets `SyncOff` and `SyncSetupOff`, which do nothing. `composeApp`'s `ReleaseSwitchTest` fails when `AccountHost` offers anything or creates an `AccountService` in a default build, when such a build asks what the device is called (`OwnDevice`, #119) or for its installation id (`InstallationId`, #117), when a part of sync is created in one, when anything but `SyncModule` uses `:core:sync`, when a `SyncTransport` binding joins the app, or when the switch is on by default; it cannot see a new button in an existing screen or a direct call, so test those yourself. Exporting grades (#134) needs no account and is in every build.
- `data/diagnostics` needs the environment variable `SENTRY_DSN` to configure (a dummy value works locally).
- Help marks (#351): an element with `Modifier.coachMarkAnchor` is explained to teachers. A UI change that moves, replaces, renames or removes it updates its mark (target, text in the three languages, `CoachMarkTargetsTest`) in the same PR.
- Wasm and iOS are not compiled by CI: check Wasm yourself when you touch shared code. iOS Kotlin compiles on Linux (`:composeApp:compileKotlinIosSimulatorArm64`); linking and running need a Mac.

## Verify
CI (`.github/workflows/gradle.yml`): `./gradlew clean jvmTest testAndroidHostTest assembleDebug`.
CI runs for `main` and `release/**`. Version 2.0 is built from `release/2.0`: see `androidApp/RELEASING.md`.
The CI `build` job reads Maven Central through Google's mirror (`.github/gradle/central-mirror.init.gradle.kts`, installed by the workflow; not in `dependency-submission`, whose graph would record the mirror as origin) because Central rate-limits shared addresses; where a Gradle run fails that way ("plugin not found"), pass it with `-I`.
Also for DI or `commonMain` changes: `./gradlew :composeApp:compileKotlinJvm :composeApp:compileKotlinWasmJs`.

## Where rules and design live
- Coding rules, workflow and ticket logs: the `felix-leyva/harness` repository.
- Accounts, sync and sharing design (epic #92): the `felix-leyva/gradingscale2design` repository, folder `sync/`.
