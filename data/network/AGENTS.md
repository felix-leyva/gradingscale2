# :data:network — REST client for the remote grade scales

## Purpose
Downloads the catalogue of country grade scales from a Firebase Realtime Database REST API, authenticated with a Firebase ID token.

## Public surface
- `networkModule` — the only hand-written public symbol. It binds `GradeScaleApi` and `BaseUrlProvider` (interfaces in `:core:domain`) and an `HttpClient`.

## How it works
- `GradeScaleApiImpl.countriesAndGrades()`: `GET <base>/countriesAndGrades.json`, a JSON object of country → array of scale names.
- `gradeScaleWithName(country, name)`: `GET <base>/gradeScales/<country>_<name>.json` → `GradeScaleDTO`; a `/` in the name is encoded.
- Errors are values: non-2xx → `RemoteError(status, description)`; any exception (I/O, parsing) → `RemoteError(0, message)`; `CancellationException` is rethrown.
- `provideGradingScaleHttpClient`: `HttpCache`, timeouts (request 15 s, connect 10 s, socket 15 s), lenient JSON ignoring unknown keys, and `FirebaseAuthPlugin`.
- `FirebaseAuthPlugin`: waits up to 5 s for a non-null token from `AuthTokenProvider` and sends it as query parameter `auth` (the Realtime Database REST convention). Without a token the request still goes out. On 401 it calls `refreshToken()` and retries once.
- Logging is off by default (`LogLevel.NONE`). If enabled, `RedactingLogger` must stay: the token is in the URL.
- Base URL: property `GRADINGSCALE_BASE_URL` in the gitignored local.properties at the repo root, baked into `BuildBaseUrls.BASE_URL` at configuration time (empty string if absent).
- Engines: OkHttp (Android, JVM), Darwin (iOS), Js (Wasm).

## Depends on / used by
- Depends on `:core:domain` and Ktor.
- Used by `:composeApp` (includes the module). `GradeScaleApi` is consumed by `RemoteSyncRepositoryImpl` in `:core:usecases:impl`.
- The `AuthTokenProvider` binding comes at runtime from `:data:authFirebase`; there is no Gradle dependency on it.

## Verify
- `./gradlew :data:network:jvmTest :data:network:testAndroidHostTest` (`src/commonTest`, Ktor `MockEngine`; the Wasm test task is disabled).
- Mutation tests: `./gradlew :data:network:pitestJvm` (default target `...network.api.*`).
- Coverage: `./gradlew :data:network:koverXmlReportJvm`.
- `./gradlew :data:network:compileKotlinWasmJs` — CI does not compile Wasm.

## Gotchas and open work
- The CI workflow provides no local.properties and no base URL, so its builds carry an empty `BASE_URL`.
- While Firebase yields no token, every request is delayed by the 5 s token wait.
- Test HTTP behaviour through `configureGradingScaleClient` / `setupAuth` on a `MockEngine` client, as the existing tests do.
