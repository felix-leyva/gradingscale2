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
- `firebase/` — Realtime Database security rules, their emulator tests and, in `review/`, the owner's scripts, for example for shares that wait for review and to restore one teacher from a backup (Node, not a Gradle module); in `stop/`, the function that switches a database off when its traffic is far above normal, deployed by hand only (#463); in `report-mail/`, what emails the owner when something is reported or waits for review, switched on in production by hand (#473). A database whose name ends in `-test` or `-dev` counts as development, every other one as production: never name a production instance so (#374).
- `tools/` — test-only modules (JVM preview renderer, fake sync server) and the tutorial video scripts.
- `build-logic/` — convention plugins (targets and shared dependencies).
- `scripts/` — render and publish PR previews; see `scripts/README.md`.
- `design-web/` — separate npm package with a web copy of the design system; see `design-web/README.md`.
- `docker/` — web deployment; see `docker/DEPLOYMENT.md`.
- `guide/` — the teacher guide on GitHub Pages (en, de, es), linked from `download.html`. A UI change that renames, moves or removes something it names updates all three pages.

## Dependency direction
- `composeApp` → `feature/*/{api,impl}`, `core/*`, `data/*`.
- `feature/<x>/impl` → `feature/<x>/api`, `core/domain`, `core/usecases/api`, `core/presentation`, `core/ui`. Never another feature, `core/usecases/impl` or `data`.
- `core/usecases/impl` and `data/*` → `core/domain` ports (`data/persistance/wasmjs-storage` depends on no project module).
- `core/sync` → `core/domain` only.
- `core/domain` depends on no project module.

## Rules shared by all modules
- Module scripts use the version catalog as `libs2` and as the generated `libs`; inside `build-logic` it is `libs`. See `build-logic/AGENTS.md`.
- `./gradlew ... ktlintCheck` exits 0 even with violations: read the output.
- Release switch (#225): version 2.0 (`release/2.0`) ships without accounts, sync and sharing; later releases of Android and the web have them. `AccountFeatures` (`core/domain`) is off unless the build is run with `-Pgradingscale.accountFeatures=true` (e.g. `./gradlew :androidApp:assembleDebug -Pgradingscale.accountFeatures=true`; sharing and sync also need `GRADINGSCALE_SHARED_URL`). Only the release commands of Android and the web pass it (`EnvironmentFilesTest`); the desktop (#161) and iOS are released without it. Never set it in a `gradle.properties`, which would reach those too. `verifyPublication` (Android) and `verifyWebAccounts` (web) refuse a release whose accounts would lack an address or Google's client. A new screen, button, menu item or background work of these features checks `AccountFeatures` (for sharing: `SharingAvailability`, which includes it) and is tested with it off. The account screens are in every build but show only through `composeApp`'s `AccountHost`, the one place that asks the switch for them. The sync engine is in every build too, but is made only by `composeApp`'s `SyncModule`, which asks the switch first; without it the app gets `SyncOff` and `SyncSetupOff`, which do nothing. `composeApp`'s `ReleaseSwitchTest` fails when `AccountHost` offers anything or creates an `AccountService` in a default build, when such a build asks what the device is called (`OwnDevice`, #119) or for its installation id (`InstallationId`, #117), when a part of sync is created in one, when anything but `SyncModule` uses `:core:sync`, when a `SyncTransport` binding joins the app, or when the switch is on by default; it cannot see a new button in an existing screen or a direct call, so test those yourself. Exporting grades (#134) needs no account and is in every build.
- Environments (#374): every build is a **development** build, unless the command line says `-Pgradingscale.env=production`. Development talks only to a development database; tasks that make something to hand out (`isReleaseTask` in `build-logic`) are refused in it, so `./gradlew build` and R8 checks need production too (they work with blank addresses). The build fails when an address belongs to the other environment.
  - Production is accepted from the command line only: from a `gradle.properties` or `-Dorg.gradle.project.…` the build refuses it. `ORG_GRADLE_PROJECT_gradingscale.env` is a trap: the start script's shell can drop a variable with a dot in its name, and then the build is silently a development one; if it reaches Gradle it is refused.
  - Development reads environment variables, then `~/.config/gradingscale2/development/` (`environment.properties`, `google-services.json`, `firebase-config.js`; another folder instead of `~/.config/gradingscale2`: `GRADINGSCALE_CONFIG_DIR`), never `local.properties` or `androidApp/google-services.json`. Those hold the production values. A module takes such a value from `environmentValues()` or `googleServicesJson()` of `build-logic`, never from a file itself.
  - Development is an app of its own: `.dev` after the Android and iOS id and the desktop folder and keychain names, other names in the browser, and the word "Development" over every screen. The production names (`BuildEnvironment.nameOf`, `WebDatabaseNames`, `StorageUtils.browserKey`, `Config.xcconfig`) must never change: the data of the released apps lies under them. The import from the old Play app can only be tried in production.
  - A database counts as development when its name ends in `-test` or `-dev` (`firebase/database-addresses.json` has the cases), every other one as production. Never name a production instance so.
  - The sign-ins are the same in both environments. A development app refuses to create an account with a password, send a password reset, delete an account or change its ways to sign in unless it is in `GRADINGSCALE_TEST_ACCOUNTS` (variable or `environment.properties`, compiled in; `TestAccountsOnly` in `/data/authFirebase`), also against the Auth emulator: list the invented addresses of a device test before you build. It does not refuse signing in (the first Google sign-in with a new address creates a sign-in) or sending the confirmation mail.
  - **Never put the address of the `-eu` database into `local.properties`**: branches from before #374 build it into every app. Pass it as an environment variable of the one production command.
  - **Before the first production build with accounts on a computer that ran development builds** (desktop, emulators): list the old data there (names and dates only) and let the owner decide what happens to it. It lies where production keeps its data, and the app would sync it to production.
- `data/diagnostics` needs the environment variable `SENTRY_DSN` to configure a production build (a dummy value works locally); a development build without it reports nothing.
- Help marks (#351): an element with `Modifier.coachMarkAnchor` is explained to teachers. A UI change that moves, replaces, renames or removes it updates its mark (target, text in the three languages, `CoachMarkTargetsTest`) in the same PR.
- Wasm and iOS are not compiled by CI: check Wasm yourself when you touch shared code. iOS Kotlin compiles on Linux (`:composeApp:compileKotlinIosSimulatorArm64`); linking and running need a Mac.

## Verify
CI (`.github/workflows/gradle.yml`): `./gradlew -p build-logic test`, `./gradlew clean jvmTest testAndroidHostTest assembleDebug`, and a look at the task graph that release tasks are refused in development.
CI runs for `main` and `release/**`. Version 2.0 is built from `release/2.0`: see `androidApp/RELEASING.md`.
The CI `build` job reads Maven Central through Google's mirror (`.github/gradle/central-mirror.init.gradle.kts`, installed by the workflow; not in `dependency-submission`, whose graph would record the mirror as origin) because Central rate-limits shared addresses; where a Gradle run fails that way ("plugin not found"), pass it with `-I`.
Test fonts (#385): on Linux every Gradle test JVM draws only with `gradle/test-fonts` (DejaVu, wired in the root `build.gradle.kts` through `FONTCONFIG_FILE`), so text has the same size on every computer; macOS and Windows use their own fonts. `FixedTestFontsTest` fails where the set is not used. Set no variable with `environment(...)` while a test task is configured: the configuration cache then keeps all variables, and a new `PREVIEW_OUTPUT_DIR` is ignored.
Also for DI or `commonMain` changes: `./gradlew :composeApp:compileKotlinJvm :composeApp:compileKotlinWasmJs`.

## Where rules and design live
- Coding rules, workflow and ticket logs: the `felix-leyva/harness` repository.
- Accounts, sync and sharing design (epic #92): the `felix-leyva/gradingscale2design` repository, folder `sync/`.
