# :data:diagnostics — crash reporting (Sentry)

## Purpose
Initialises Sentry crash reporting on Android, iOS and desktop; does nothing on web.

## Public surface
- `diagnosticsModule` — binds `DiagnosticsProvider` (interface in `:core:domain`, one method `initDiagnostics()`).

## How it works
- `App()` in `:composeApp` calls `initDiagnostics()` from a `LaunchedEffect`.
- Android, iOS, JVM bind `CommonDiagnosticsProviderImpl`: `Sentry.init` with the DSN from the generated `BuildConfig.SENTRY_DSN`, `sendDefaultPii = false`, `attachViewHierarchy = true`.
- Web binds `WebMainDiagnosticsProviderImpl`, an empty implementation.
- The platform choice is the `expect fun nativeDiagnosticsModule()`.
- The Sentry SDK dependency is not declared in `build.gradle.kts`; the Sentry Kotlin Multiplatform Gradle plugin adds it.

## Depends on / used by
- Depends on `:core:domain`; Sentry KMP and BuildConfig Gradle plugins.
- Used by `:composeApp`.

## Verify
- No test sources. `./gradlew :data:diagnostics:compileKotlinJvm :data:diagnostics:compileKotlinWasmJs` (CI covers JVM and Android through dependent builds, not Wasm).

## Gotchas and open work
- `build.gradle.kts` throws at configuration time if env `SENTRY_DSN` is unset, which breaks every Gradle command in the repo, not only this module. A dummy value is enough locally.
- `App()` is composed again with each new composition (e.g. a new Activity), so `initDiagnostics()` can run more than once per process.
- Errors and warnings are not logged to Sentry yet (TODO in `DiagnosticsProvider` in `:core:domain`).
- The `sentryAvailable` source set is declared but holds no code or dependencies.
- On iOS the native Sentry package and symbol upload are set up in the Xcode project under `/iosApp`; keep its pinned `sentry-cocoa` version compatible with the KMP SDK.
