# :data:diagnostics — crash reporting (Sentry)

## Purpose
Initialises Sentry crash reporting on Android, iOS and desktop; does nothing on web.

## Public surface
- `diagnosticsModule` — binds `DiagnosticsProvider` (interface in `:core:domain`, one method `initDiagnostics()`).

## How it works
- `App()` in `:composeApp` calls `initDiagnostics()` from a `LaunchedEffect`.
- Android, iOS, JVM bind `CommonDiagnosticsProviderImpl`: `Sentry.init` with the DSN from the generated `BuildConfig.SENTRY_DSN`, the release from `sentryRelease()`, the environment (`development` or `production`, #374), `sendDefaultPii = false`, `attachViewHierarchy = true`.
- The release must be set: the KMP SDK writes its options over the platform defaults, and without a release no session starts (#305). `sentryRelease()` is per platform: Android `<applicationId>@<versionName>+<versionCode>` and desktop `<desktopPackageName>@<appVersion>` from the version catalog, iOS from the app bundle, web none.
- With a blank DSN nothing starts.
- Web binds `WebMainDiagnosticsProviderImpl`, an empty implementation.
- The platform choice is the `expect fun nativeDiagnosticsModule()`.
- The Sentry SDK dependency is not declared in `build.gradle.kts`; the Sentry Kotlin Multiplatform Gradle plugin adds it.

## Depends on / used by
- Depends on `:core:domain`; Sentry KMP and BuildConfig Gradle plugins.
- Used by `:composeApp`.

## Verify
- `./gradlew :data:diagnostics:jvmTest :data:diagnostics:compileKotlinWasmJs` (CI runs the test, not Wasm; iOS with `:data:diagnostics:compileKotlinIosSimulatorArm64`).

## Gotchas and open work
- In a production build `build.gradle.kts` throws at configuration time if env `SENTRY_DSN` is unset, which breaks every Gradle command in the repo, not only this module. A dummy value is enough locally.
- `App()` is composed again with each new composition (e.g. a new Activity), so `initDiagnostics()` can run more than once per process.
- Errors and warnings are not logged to Sentry yet (TODO in `DiagnosticsProvider` in `:core:domain`).
- The `sentryAvailable` source set is declared but holds no code or dependencies.
- On iOS the native Sentry package and symbol upload are set up in the Xcode project under `/iosApp`; keep its pinned `sentry-cocoa` version compatible with the KMP SDK.
