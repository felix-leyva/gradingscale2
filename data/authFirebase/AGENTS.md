# :data:authFirebase — anonymous Firebase auth tokens

## Purpose
Signs the user in to Firebase anonymously and publishes the ID token that `:data:network` sends with its requests.

## Public surface
- `authModule` — binds `AuthTokenProvider` and `AuthInitializer` (interfaces in `:core:domain`); on desktop also `AnalyticsProvider`.
- `JSAuthTokenProviderImpl` (Wasm) and the `external` Firebase JS declarations in `src/wasmJsMain` are public too.

## How it works
- Two separate token state machines:
  - Android, iOS, JVM: `AuthTokenProviderImpl` in `src/firebaseAvailable` (a hand-made source set over GitLive `firebase-auth`). Collection starts lazily on the first `getTokenFlow`/`refreshToken`, signs in anonymously and follows `idTokenChanged`.
  - Web only: `FirebaseAuthTokenProvider` in `src/commonMain` (SDK-free, behind `AuthGateway`), adapted to the Firebase JS SDK by `JSAuthTokenProviderImpl`.
- Both: the flow is `null` until a real token exists (never a placeholder), `refreshToken()` forces a server refresh and returns `Result`, cancellation is rethrown.
- Web rules worth keeping: only the newest fetch for the still-current user may publish (sequence numbers), sign-out clears the token before signing in again, and it catches `Throwable` because `JsException` is not an `Exception`.
- Firebase initialisation per platform: Android by the google-services plugin in `/androidApp`; iOS by `FirebaseApp.configure()` in Swift; web by firebase-config.js; desktop by `AuthInitializerImpl`, run when the token provider is created.
- Desktop options come from generated `BuildResources`, read from google-services.json of `/androidApp` by `configureFirebaseBuildConfig()` in `/build-logic`. Its `InMemoryFirebasePlatform` keeps the session in memory only, so it is not kept across restarts.

## Depends on / used by
- Depends on `:core:domain`, Napier; GitLive `firebase-auth` except on Wasm; Firebase BoM on Android.
- Used by `:composeApp`. The token is consumed by `:data:network` through `AuthTokenProvider`.

## Verify
- `./gradlew :data:authFirebase:jvmTest :data:authFirebase:testAndroidHostTest` (`src/commonTest` tests the web state machine; `src/jvmTest` tests the GitLive one and the desktop init).
- `./gradlew :data:authFirebase:compileKotlinWasmJs` — CI does not compile Wasm, and the Wasm test task is disabled.

## Gotchas and open work
- A fix to token behaviour usually has to be made in both state machines; they do not share code and differ in their ordering guarantees.
- Without google-services.json the desktop constants are empty strings and only a warning is printed.
- #153: `configureFirebaseBuildConfig()` calls `.get()` during configuration (despite its "lazy" comment), so the first build that creates google-services.json from `GOOGLE_SERVICES` has empty constants.
- The desktop `AnalyticsProvider` only prints; no other platform binds it and no code calls `logEvent`.
- The web SDK (10.7.1, compat) is loaded from the CDN by `/composeApp/src/wasmJsMain/resources/index.html`, not by Gradle.
