# build-logic — Gradle convention plugins

## Purpose
Included build (`pluginManagement { includeBuild }` in `/settings.gradle.kts`) holding the precompiled script plugins that define targets and shared dependencies of the modules.

## Public surface (plugin ids in `src/main/kotlin`) and users
- `kmp-library-pure` — KMP targets plus coroutines, Arrow, immutable collections, test libs; no Koin/Compose. `:core:domain`, `:core:sync`, `:core:usecases:api`, `:tools:fake-sync`.
- `kmp-library-di` — the above plus Koin compiler plugin and Koin. `:core:usecases:impl`.
- `kmp-compose-runtime` — plus Compose runtime, Molecule, ViewModel. `:core:presentation`.
- `kmp-compose-feature-api` — pure plus serialization, Compose runtime/UI, Navigation 3. All feature `:api`.
- `kmp-compose-feature-impl` — runtime plus Material 3, Haze, Koin Compose, resources; `jvmTest` gets Compose UI test and `:tools:preview-renderer`. All feature `:impl` and `:core:ui`. (`compose-ui-tooling-preview` stays in `commonMain`; `compose-preview-tooling` / `ui-tooling` is debug-only in `:androidApp`.)
- `multiplatform-plugin` = `multiplatform-lib` (targets) + `multiplatform-dependencies` (Koin, coroutines, Arrow, test libs). The `:data:*` modules except `wasmjs-storage`.
- `android-backup-exclusion` (with `VerifyBackupExclusionTask`) — build check that no app data reaches a system backup. `:androidApp`.
- `android-google-return` (with `VerifyGoogleReturnTask` over `googleReturnProblems`) — build check that the Activity for Google's answer is on only in a build with accounts (#279). `:androidApp`.
- `android-release-hygiene` (with `VerifyReleaseManifestTask`) — build check that no `PreviewActivity` / `ui.tooling` component leaks into the merged release manifest. `:androidApp`.
- `android-release-publishing` — release signing (priority: `-Pgradingscale.signingFile`, `ANDROID_KEYSTORE_*`/`ANDROID_KEY_*` env vars, then `~/.config/gradingscale2/release/signing.properties`; partial env config fails fast) and Gradle Play Publisher (internal testing track, accepts `ANDROID_PUBLISHER_CREDENTIALS` as file path or raw JSON). Its task `verifyPublication` (`RefuseIncompleteReleaseTask` over `publicationProblems`), on which `publish*` and `upload*Private*` depend, refuses a build that is unsigned or has no `GRADINGSCALE_BASE_URL`, and with accounts one without `GRADINGSCALE_SHARED_URL`, a plain https `GRADINGSCALE_WEB_APP_URL` or a web OAuth client of the published app in google-services.json. `bundleRelease` does not depend on it: name it in the same command. `:androidApp`, see its `RELEASING.md`.
- `android-environment` (with `WriteGoogleServicesTask`) — id, label and google-services.json of a development build, and in every build the manifest placeholder `accountFeatures` from the release switch (`hasAccountFeatures()`). It sets the file in `afterEvaluate` inside `onVariants`, because the google-services plugin sets its own while it registers its task. `:androidApp`.
- `production-only-releases` (with `RequireProductionEnvironmentTask`) — makes the tasks of `isReleaseTask` depend on `requireProductionEnvironment`, which fails in a development build. `:androidApp`, `:composeApp`.
- `web-environment` (with `WriteEnvironmentTask`) — `environment.txt` in the web build and, in development, `firebase-config.js` from the development folder instead of the source folder. `:composeApp`.
- `web-account-check` — in a production build with accounts `wasmJsBrowserDistribution` depends on `verifyWebAccounts` (`RefuseIncompleteReleaseTask` over `webAccountProblems`): `GRADINGSCALE_SHARED_URL` and a real `googleClientId` in `src/wasmJsMain/resources/firebase-config.js`, of the same project as its `messagingSenderId`. `:composeApp`.
- `sonarqube-base` — root `/build.gradle.kts`. `sentry-android` — `:androidApp` (embeds ProGuard UUID, disables auto-install & tracing instrumentation, uploads mapping, in production builds only, when `SENTRY_ORG`/`SENTRY_PROJECT_NAME`/`SENTRY_AUTH_TOKEN` are set or controlled via `-Pgradingscale.uploadSentryMapping`).
- Helpers in `src/main/kotlin/extensions`: `buildEnvironment()`, `environmentValues()` (the addresses, checked, and the test accounts), `hasAccountFeatures()`, `developmentFile()`, `googleServicesJson()`, `configureFirebaseBuildConfig()` (used by `/data/authFirebase`), `sonarQubeBaseConfig()`, `skipSonarqube()` (unused), `gitBranch()`.

## How it works
- All library plugins target `androidLibrary` (AGP 9 KMP), `jvm`, `iosArm64`, `iosSimulatorArm64`, `wasmJs`, with SDK and Java levels from the catalog. Android host tests return default values (Molecule's clock).
- Two base families with different defaults: `kmp-library-pure` disables the Wasm test task and Android resources; `multiplatform-lib` enables Android resources and leaves the Wasm test task on (data modules disable it themselves).
- `kmp-library-pure` also disables `checkComposeUiTestConfigurationForWasmJs`, which would fail Compose UI tests although Wasm tests never run.
- Namespaces are set by each module, not here.
- Catalog: `/gradle/libs.versions.toml` is `libs2` in module scripts (declared in `/settings.gradle.kts`); here and as `libs.versions.*` in modules it is `libs`, generated by the plugin `de.felixlf.libs-catalog-generator` (e.g. `android-compileSdk` → `libs.versions.androidCompileSdk`, `koin-core` → `libs.libraries.koinCore`).
- A plugin used inside a convention plugin needs its Gradle artifact in `build.gradle.kts` here.

## Environments (#374; rules for users in the root `AGENTS.md`)
- `buildEnvironmentOf` takes production from the start parameters (`-P`) only, and reads the property from any source just to refuse it. Do not read `gradingscale.env` anywhere else.
- `BuildEnvironment.nameOf` gives every name that differs its `.dev`; production keeps the text it is given.
- `DatabaseAddress` decides by the name of the database, as `firebase/review` does; both are tested with `firebase/database-addresses.json`. Its errors name the variable, never the address: CI logs are public.
- `EnvironmentValues.testAccounts` is always empty in production: real addresses must not get into a released app.
- Read variables and files through `providers`, so that the configuration cache notices a change.
- `googleServicesFor`: development loses `firebase_url` and, until `….dev` is registered at Firebase, gets a copy of the published client without `oauth_client` (no Google button). Null means nothing usable; each caller decides what that is (Android: `placeholderGoogleServices`, desktop: an empty key).
- `isReleaseTask` goes by names. After an update of AGP, Compose, Play Publisher or Conveyor look at the CI step "Release tasks are refused in development", and check by hand what it does not cover: the installer formats of macOS and Windows, `publish*`, `upload*`, Conveyor. That step also needs `-m` to succeed, because an error message can name the guard too.
- The guard is a dependency, not the first task: tasks of other modules may run before the refusal, but nothing of the release.

## Depends on / used by
- Depends on the Gradle plugin artifacts (AGP, Kotlin, Compose, Koin compiler, SQLDelight, Sentry, …).
- Used by the root project and modules as listed above. ktlint, Kover and compiler flags are in `/build.gradle.kts`, not here.

## Verify
- `./gradlew -p build-logic test` (from the root `:build-logic:test` fails with a class loader error; `gradle.properties` here is for this command). The plugins themselves are verified by the consumers: `./gradlew clean jvmTest testAndroidHostTest assembleDebug` (CI), plus `./gradlew :composeApp:compileKotlinWasmJs` (CI compiles no Wasm or iOS).

## Gotchas and open work
- A change here affects many modules at once; check a `:core`, a feature and a data module.
- `sentry-android` skips mapping upload (instead of failing configuration) when `SENTRY_ORG`, `SENTRY_PROJECT_NAME`, or `SENTRY_AUTH_TOKEN` is unset.
- The `pitestJvm` task is copy-pasted in module build files; there is no convention plugin for it.
