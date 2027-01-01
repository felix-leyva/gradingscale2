# :data:network — REST clients: grade scale catalogue, sync transport and shared catalogue

## Purpose
Downloads the catalogue of country grade scales from a Firebase Realtime Database REST API, authenticated with a Firebase ID token. Also holds the sync transport, which talks to the teacher's data with the teacher's account, and the client of the public shares, and tells the sync worker when a network is back.

## Public surface
- `networkModule` — binds `GradeScaleApi`, `ExampleRubricApi` and `BaseUrlProvider` (interfaces in `:core:domain`), an `HttpClient`, `SharedCatalog`, `AccountFeatures`, `SharingAvailability`, `SyncServer`, `AccountDeletionServer`, `AccountShares`, `AnonymousShares` and `ConnectionReturns`.
- `rtdbSyncTransport(databaseUrl, uid, deviceId, accounts)` (`network/sync`) — a `SyncTransport`. The app gets one for each account and device from `SyncServer`, so it is never bound itself. `SyncServer` knows the address, not the release switch, which `SyncModule` of `:composeApp` asks before it.
- `rtdbSharedCatalog(databaseUrl, accounts, anonymous)` (`network/sharing`) — a `SharedCatalog`; the app's one is bound in `networkModule` (its screens are in `:feature:sharing` and `:feature:importer`).

## How it works
- `GradeScaleApiImpl.countriesAndGrades()`: `GET <base>/countriesAndGrades.json`, a JSON object of country → array of scale names.
- `gradeScaleWithName(country, name)`: `GET <base>/gradeScales/<country>_<name>.json` → `GradeScaleDTO`; a `/` in the name is encoded.
- `ExampleRubricApiImpl.rubrics(language)` (#350): `GET <base>/exampleRubrics/v1/<language>.json`, all examples of a language at once. `null` (nothing uploaded) is an empty list; an entry that cannot be used is left out, never the list. Another format gets a node beside `v1`.
- Errors are values: non-2xx → `RemoteError(status, description)`; any exception (I/O, parsing) → `RemoteError(0, message)`; `CancellationException` is rethrown.
- `provideGradingScaleHttpClient`: `HttpCache`, timeouts (request 15 s, connect 10 s, socket 15 s), lenient JSON ignoring unknown keys, and `FirebaseAuthPlugin`.
- `FirebaseAuthPlugin`: waits up to 5 s for a non-null token from `AuthTokenProvider` and sends it as query parameter `auth` (the Realtime Database REST convention). Without a token the request still goes out. On 401 it calls `refreshToken()` and retries once.
- Logging is off by default (`LogLevel.NONE`). If enabled, `RedactingLogger` must stay: the token is in the URL.
- Base URL: `GRADINGSCALE_BASE_URL`, from `environmentValues()` of `/build-logic` (#374): the environment variable first, then the file of the build's environment (production: gitignored `local.properties`; development: `environment.properties`, root `AGENTS.md`). An address of the other environment fails the build. It is baked into `BuildBaseUrls.BASE_URL` at configuration time (empty string if absent). It is the root of the instance with the catalogue; after a change every platform has to be rebuilt. The rules of the three nodes are in `firebase/database.rules.json`.
- Shared database: `GRADINGSCALE_SHARED_URL`, read the same way but never kept in `local.properties` (root `AGENTS.md`), root of the database with `/shared` and the synced data (the EU one, #115). Empty, or the release switch off (next line): `SharingAvailability` is false, the app shows nothing about sharing, and the bound `SharedCatalog` answers `Disabled` without sending anything. Empty: `SyncServer.isConfigured` is false. Empty or switched off: `AccountDeletionServer.isConfigured` is false, and it sends nothing and never answers with a success.
- Release switch: Gradle property `gradingscale.accountFeatures` (#225), `false` unless the build command passes `-Pgradingscale.accountFeatures=true`; bound as `AccountFeatures`. Not read from `local.properties`. Pass it on the command line only: in a `gradle.properties` (repository or user home) it would reach the releases without accounts (desktop, iOS) too.
- Engines: OkHttp (Android, JVM), Darwin (iOS), Js (Wasm).

## Sync transport (`network/sync`)
- Its own `HttpClient`, one per process: no `FirebaseAuthPlugin` (it repeats requests and can send an anonymous token), no `Logging` (URL has the token, bodies have pupil names). Do not share the catalogue client.
- Token as `auth` query parameter from `syncToken(uid)`, before every request.
- `push` is `Refused` only for 400, 401, 403, 413 (this request wrote nothing; an earlier copy of the batch may have, so the ack is read first); any other failure is `Unclear`, and the ack has to tell. Redirects of a `PATCH` are not followed.
- `syncEngineClient` turns OkHttp's silent retry off (`SyncHttpClientRetryTest`): it repeats a `PATCH` on a dropped connection. Darwin and the browser cannot be told, which is why `Refused` promises no more than above.
- `writeOwnDevice` and `removeOwnDevice` are a `PATCH` too, but no `PushOutcome`: no ack proves them, and a lost answer is `Unreachable` although it may have arrived.
- Limits: meta, config, account state, device entry 15 s; push and pull 120 s (a shorter one would resend a 1 MB batch for ever).
- Doorbell: SSE on `meta/lastWrite`. From spike S0: the catch-all `Accept` header must be removed (else plain JSON comes back), OkHttp needs a socket timeout above the 30 s keep-alive, the web engine ignores it, so `doorbellSignals` also ends a silent stream after 70 s. Every end reconnects with 2 s doubling to 5 min.

## Deleting the account online (`network/sync`, #123)
- `RtdbAccountDeletionServer` uses the sync client. Order and meaning of a failure: `:core:domain`, "Sync transport".
- The data goes with one `DELETE` of `/users/{uid}`, always with `writeSizeLimit=unlimited` and the long limits: the rules allow no deleting in pieces. Tried on the emulator with 10,000 rows; that a real instance takes the parameter with a user's token is not verified.

## Back online (`network/connection`)
- `NetworkReturns` implements `ConnectionReturns` for all platforms over a cold `Flow<Boolean>` "has a network": one signal for each change from no network to a network, none for the state at the beginning. It never throws; after a failure it logs the class name and ends.
- The sync worker asks for it, and the hand-over of shares (`:core:usecases:impl`). Binding or creating it registers nothing at the system, only collecting does, and each collector on its own.
- Android: `defaultNetwork`, default network callback, needs `ACCESS_NETWORK_STATE` (declared in `:androidApp`). iOS: `networkPath`, `nw_path_monitor`. Web: `browserNetwork`, `online`/`offline` of the window.
- Desktop: `watchedNetwork` looks every 5 s for an interface with an address that is neither loopback nor link-local (a Mac keeps interfaces with link-local ones up all the time). A VPN or docker address hides a loss; the worker then only waits longer.
- It is a hint and must never block a request: a platform can be wrong about being offline.

## Shared catalogue (`network/sharing`)
- Own client: no auth plugin, no logging, no OkHttp resend. Errors are `SharingError`s without texts.
- Reads use the anonymous token, so they work signed out. Writes use the account while signed in, else the anonymous session; an expired sign-in is `SignInNeeded`, never anonymous. uid and provider are read from the token which is sent (`TokenClaims`), because the rules test those. Only an anonymous session's share waits for review: a confirmed address makes no difference to sharing (sync needs one).
- The first request of an operation proves the token (one renewal after a 401). The server says 401 for every refusal, so after a refused or unanswered `PATCH` the outcome is read back: an own item means success. `TooSoon` comes from this instance's last publish or the owner's list; keep one instance.
- Removal also cleans up entries whose item an admin removed.
- A publish reads the sharer code of its identity (`SharerCodes`, `publishers/{uid}`) and claims a new one in the same `PATCH` if there is none; of two first publishes at once one is refused, and its retry finds the code. `DemandedRules` reads the version of the sharing rules from the switches it has already: missing is 1, not a whole number of at least 1 is `Disabled`, above `SharingRules.VERSION` is `NewerApp`, and in both cases nothing is sent.
- "My shared items" (`SharedOwnList`) reads `byOwner/{uid}` and then `items/{id}/listed` per line: `null` = gone (hidden, nothing is deleted), `false` = waits for review. One failed read fails the list.
- `RtdbAccountShares` (#138) lists and stops for one named account while deleting it: the session and the token must carry that uid, else `SignInNeeded`, and there is no anonymous session in it (`NoAnonymousSession`). `retireSharer` removes the account's `publishers` and `terms` entries and retires its code, which the rules take only after the marker; a failure is read back, and it is safe to repeat. Without the release switch or a server it is `UnconfiguredAccountShares`, which sends nothing. Contract: `AccountSharesContract`, against the fake and the rules.
- `RtdbAnonymousShares` (#138) hands the anonymous session's shares to an account, with the anonymous token alone. One `PATCH` moves `owners` and both list lines of every item whose line `AnonymousLines` finds movable: lines without an item stay, and an owner entry that is not readable (held by the review script) is `Partly`. A refusal does not name its line, so after one it looks again and sends each item in a request of its own. No read-back after a lost answer: the next call finds what is left. Contract: `SharedHandOverContract`, against the fake and the rules.
- A report (`SharedReporting`) always uses the anonymous session, so it works signed out and with an expired account. After a 401 with the item still there, the answer is `AlreadyReported`: the rules refuse nothing else in a well-formed report. A report of the person (`reportPerson`) also reads `meta/by`: another code than the reader saw is someone else's item under the id, so `NotFound`.

## Depends on / used by
- Depends on `:core:domain`, Ktor and Napier (`NetworkReturns` only: never log a request); its tests on `:tools:fake-sync`.
- Used by `:composeApp` (includes the module). `GradeScaleApi` is consumed by `RemoteSyncRepositoryImpl` in `:core:usecases:impl`.
- The `AuthTokenProvider` binding comes at runtime from `:data:authFirebase`; there is no Gradle dependency on it.

## Verify
- `./gradlew :data:network:jvmTest :data:network:testAndroidHostTest` (`src/commonTest`, Ktor `MockEngine`; the Wasm test task is disabled).
- `GradeScaleApiEmulatorTest` and `ExampleRubricApiEmulatorTest` (`jvmTest`; the second with the data file of `/firebase/catalogue`) run these clients against the real rules, in `rtdbEmulatorTest`.
- The sharing contract (`Shared*Contract`) runs the same way: against `FakeSharedServer` in `jvmTest` and against the rules in `rtdbEmulatorTest`. A change to `/shared` in the rules goes through both.
- The sync contract (`Sync*Contract` and `AccountDeletionContract` in `commonTest`) runs against `FakeSyncServer` in `jvmTest` and against the real rules with `npx --yes firebase-tools@15.11.0 emulators:exec --config firebase/firebase.json --only database --project demo-gradingscale "./gradlew :data:network:rtdbEmulatorTest"` (Java 21 for the emulator; CI: `sync-transport.yml`). `syncContract` starts with accepted terms for students' data, or no first push would pass; `SyncTermsContract` starts without. Classes named `*EmulatorTest` run only there. A change to the rules or the fake goes through both.
- `NetworkReturnsTest` and `WatchedNetworkTest` cover the rules of "back online"; the Android, iOS and web sources are only compiled. Look at them on a device after a change.
- The mock engine has no server-sent events: test the stream against the emulator, the reconnect loop with `DoorbellStream`.
- Mutation tests: `./gradlew :data:network:pitestJvm` (default target `...network.api.*`; `*EmulatorTest` is left out).
- Coverage: `./gradlew :data:network:koverXmlReportJvm`.
- `./gradlew :data:network:compileKotlinWasmJs` — CI does not compile Wasm.

## Gotchas and open work
- The normal CI workflow provides no addresses, so its builds carry an empty `BASE_URL` and `BuiltEnvironmentTest` checks nothing there: after a change run `GRADINGSCALE_BASE_URL=https://demo-x-test.firebaseio.com ./gradlew :data:network:jvmTest`; the release workflow supplies `GRADINGSCALE_BASE_URL` via environment variable.
- While Firebase yields no token, every request is delayed by the 5 s token wait.
- Test HTTP behaviour through `configureGradingScaleClient` / `setupAuth` on a `MockEngine` client, as the existing tests do.
