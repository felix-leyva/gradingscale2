# :data:authFirebase — Firebase auth: anonymous token, desktop account

## Purpose
Signs the user in to Firebase anonymously and publishes the ID token that `:data:network` sends with its requests. On desktop it also holds the teacher's email/password account, a separate identity.

## Public surface
- `authModule` — binds `AuthTokenProvider` and `AuthInitializer` (interfaces in `:core:domain`); on desktop also `AnalyticsProvider` and `AccountService` (no binding elsewhere yet).
- `JSAuthTokenProviderImpl` (Wasm) and the `external` Firebase JS declarations in `src/wasmJsMain` are public too.

## How it works
- Two separate token state machines:
  - Android, iOS, JVM: `AuthTokenProviderImpl` in `src/firebaseAvailable` (a hand-made source set over GitLive `firebase-auth`). Collection starts lazily on the first `getTokenFlow`/`refreshToken`, signs in anonymously and follows `idTokenChanged`.
  - Web only: `FirebaseAuthTokenProvider` in `src/commonMain` (SDK-free, behind `AuthGateway`), adapted to the Firebase JS SDK by `JSAuthTokenProviderImpl`.
- Both: the flow is `null` until a real token exists (never a placeholder), `refreshToken()` forces a server refresh and returns `Result`, cancellation is rethrown.
- Web rules worth keeping: only the newest fetch for the still-current user may publish (sequence numbers), sign-out clears the token before signing in again, and it catches `Throwable` because `JsException` is not an `Exception`.
- Firebase initialisation per platform: Android by the google-services plugin in `/androidApp`; iOS by `FirebaseApp.configure()` in Swift; web by firebase-config.js; desktop by `AuthInitializerImpl`, run when the token provider is created.
- Desktop options come from generated `BuildResources`, set by `configureFirebaseBuildConfig()` in `/build-logic` from google-services.json of `/androidApp`, or from env `GOOGLE_SERVICES` if that file is missing. The session survives restarts (below).

## Desktop account (`src/jvmMain/…/account`)
- `RestAccountService` talks to the Auth REST API with its own Ktor client: no SDK, no logging plugin, never the anonymous identity. Never log a throwable or a server message: both can quote input.
- `AccountState` is the only writer of the session. Except password reset, network calls run one at a time; `signOut` does not wait for them and drops the answers of calls made before it, queued ones too. Only a rejected refresh gives `SignInExpired`; offline, 429 and 5xx change nothing.
- `account.bin` has its own OS key and **no owner-only fallback**: without a keychain the account lasts one run (`survivesRestart = false`). A file which is there but cannot be opened is `SignInExpired(null)`, never "signed out".
- Two app instances are not supported: each keeps its own copy in memory, so the last writer wins and a previous account can come back.

## Desktop session storage (`src/jvmMain`)
- `SessionFirebasePlatform` sends only the signed-in user (`…FIREBASE_USER`) to a `SecretStore`; it never throws, because the SDK calls it on network threads.
- `secrets/` has no Firebase imports; the account client uses it too. `EncryptedFileSecretStore` keeps an AES-256-GCM JSON map in the app data folder: `session.bin` here, `account.bin` for the account.
- Only the random file key goes to the OS: DPAPI on Windows (`session.dpapi`), the login keychain through `/usr/bin/security` on macOS, Secret Service (libsecret via JNA) on Linux. Without one, an owner-only `session.key` file, which is weaker: copying the folder is then enough.
- The file header names where its key is; an existing file is only opened there.
- Only a missing file, bad content or a confirmed missing key starts a new session. Any other failure keeps that run in memory and leaves the file untouched; the decision is made once per process.
- Every keychain call has a 5 s limit, so a first launch with a locked keychain stays on the file fallback for good, and a late unlock gives a throwaway user for that run.

## Depends on / used by
- Depends on `:core:domain`, Napier; GitLive `firebase-auth` except on Wasm; Firebase BoM on Android; `jna-platform`, `appdirs`, Ktor (OkHttp) and kotlinx.serialization JSON on desktop.
- Used by `:composeApp`. The token is consumed by `:data:network` through `AuthTokenProvider`.

## Verify
- `./gradlew :data:authFirebase:jvmTest :data:authFirebase:testAndroidHostTest` (`src/commonTest` tests the web state machine; `src/jvmTest` tests the GitLive one, the desktop init, the secret store, a session restart and the account client against `FakeAuthServer`). No test may call the real project.
- `LibSecretRoundTripTest` is skipped by default (CI has no keyring); its KDoc says how to run it against a throwaway `gnome-keyring`. Run it after touching the libsecret code.
- `./gradlew :data:authFirebase:compileKotlinWasmJs` — CI does not compile Wasm, and the Wasm test task is disabled.

## Gotchas and open work
- The Firebase SDK deletes the stored user when a token refresh gets any non-2xx answer (429 and 5xx too).
- libsecret searches must not match the schema name: on a locked GNOME keyring that finds nothing, which reads as "no key".
- The Windows and macOS keychain calls are only tested against fakes. libsecret is tested with GNOME Keyring only: a provider that hides items while locked would read as "no key" and replace the session. Any DPAPI unwrap error also counts as "no key".
- The account client is not checked against the real project (#100); Android, iOS and web have none yet.
- A fix to token behaviour usually has to be made in both state machines; they do not share code and differ in their ordering guarantees.
- Without google-services.json and `GOOGLE_SERVICES` the desktop constants are empty strings and only a warning is printed. They are read during configuration, so a task that writes the file is too late for that build.
- The desktop `AnalyticsProvider` only prints; no other platform binds it and no code calls `logEvent`.
- The web SDK (10.7.1, compat) is loaded from the CDN by `/composeApp/src/wasmJsMain/resources/index.html`, not by Gradle.
