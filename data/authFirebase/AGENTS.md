# :data:authFirebase — Firebase auth: anonymous token, teacher account

## Purpose
Signs the user in to Firebase anonymously and publishes the ID token that `:data:network` sends with its requests. It also holds the teacher's account, a separate identity: email/password everywhere, Google on Android and web (#102) and on desktop through a page of the web app (#105).

## Public surface
- `authModule` — binds `AuthTokenProvider`, `AuthInitializer` and `AccountService` (which includes `AccountSignInMethods`; interfaces in `:core:domain`); on desktop also `AnalyticsProvider`.
- `JSAuthTokenProviderImpl` (Wasm) and the `external` Firebase JS declarations in `src/wasmJsMain` are public too.

## How it works
- Two separate token state machines:
  - Android, iOS: `AuthTokenProviderImpl` in `src/firebaseAvailable` (a hand-made source set over GitLive `firebase-auth`). Collection starts lazily on the first `getTokenFlow`/`refreshToken`, signs in anonymously and follows `idTokenChanged`.
  - Web and desktop: `FirebaseAuthTokenProvider` in `src/commonMain` (SDK-free, behind `AuthGateway`), adapted to the Firebase JS SDK by `JSAuthTokenProviderImpl` and to the Auth REST API by `RestAnonymousAuth` (below).
- Both: the flow is `null` until a real token exists (never a placeholder), `refreshToken()` forces a server refresh and returns `Result`, cancellation is rethrown.
- Rules of `FirebaseAuthTokenProvider` worth keeping: only the newest fetch for the still-current user may publish (sequence numbers), sign-out clears the token before signing in again, and it catches `Throwable` because `JsException` is not an `Exception`.
- Firebase initialisation per platform: Android by the google-services plugin in `/androidApp`; iOS by `FirebaseApp.configure()` in Swift; web by firebase-config.js. Desktop has no Firebase SDK, so nothing to initialise.
- The desktop API key comes from generated `BuildResources`, set by `configureFirebaseBuildConfig()` in `/build-logic` from the client of our app in google-services.json. Production: the file of `/androidApp`, or env `GOOGLE_SERVICES` if it is missing. Development: that variable, or the file of the development folder (#374).

## Account on Android, iOS and web (`…/account`)
- One state machine (`SdkAccountService` + `SdkAccountState`, `commonMain`) over `AccountGateway`: GitLive in `firebaseAvailable` (Android, iOS), `js()` externals in `wasmJsMain`. Tests fake that seam.
- It signs in on a second Firebase app `account`: on the default one it would replace the anonymous user. `accountAuth()` creates it natively (GitLive cannot copy the app options on iOS); on iOS its `useAppLanguage()` call also waits for the keychain load, so keep it before any read.
- **Never use GitLive's `auth.android` or `auth.ios`:** in 2.7.0 both return the default app's Auth, not the wrapped one (#104 QA). Android takes `nativeAccountAuth()`, iOS `FIRAuth.authWithApp`. `NativeAuthAccessorTest` reads the sources for the two imports.
- The SDKs forget a rejected user, so `SignedInAccountDao` (`:data:persistance:sharedprefs`) keeps who signed in: marker without user = `SignInExpired`. Only `SdkFailureCodes.sessionEnding` answers to token, reload, confirmation and deletion expire a session; sign-out clears the marker first. Android reports some rejections (a deleted account) as a code-less `FirebaseException`; `GitLiveFailures.kt` keeps only the `[CODE]` of its message.
- `session` is `Restoring` until the SDK's first auth event; `survivesRestart` is always true here.
- A sign-in or create which has reached the SDK is not cancellable (waiting in the queue is): cancelled with no sign-out, it still signs in.
- Without `firebase-config.js` on web, sign-in, create and reset give `Unexpected("no-firebase")`, sign-out `Unexpected("sign_out")`, token, reload and confirmation `NotSignedIn` or `SessionExpired`.

## Google sign-in (Android and web, #102)
- `AccountService.signInWithGoogle` opens Google's page and signs in to Firebase in one call; it takes the queue and the state steps of an email sign-in. `canSignInWithGoogle` is false on iOS (not wired up), on desktop without a web app address (below), on Android without a web OAuth client in google-services.json (no text `default_web_client_id`) or without `BuildResources.WEB_APP_URL` (`googleReturnAddress`: https, or http to this computer), and on web without `googleClientId` in `firebase-config.js` (or without the file).
- Android: `BrowserGoogleSignIn` asks `BrowserGooglePage` for a checked ID token and gives it to Firebase as a credential (`setIdTokenWithRawNonce`): sign in, confirm and add take the same path. For the last two the user is read before the page opens and compared when the answer comes. Never go back to Firebase's page or to Android's own Google dialog: both bring name or picture along (`GoogleScopeTest`).
  - The page opens in a Custom Tab over the app, else in the browser app (`openBrowserTab`). `androidApp`'s manifest lists browsers in `<queries>`, or no tab would be found.
  - **The way back** is in few places: `googleReturnAddress` (the page of the web app to which Google sends the answer), `composeApp/src/accountWebResources/google-return-app.js` (the `intent:` address: host, path, package by the page's own host), `androidApp`'s manifest entry, the start `app.` of the state in `GoogleAttempt`, and `GoogleReturnActivity`. `AccountWebResourcesTest` in `:composeApp` compares them. The target is `https` **and** names our package: Chrome gives a custom scheme to any app that asked for it, whatever the package. The host ends in `.invalid`, so no server can get the token.
  - `GoogleReturnActivity` offers the answer to `PendingGoogleAnswer` and opens the app, which closes the tab. Anybody can call it; without the state of the waiting attempt it only opens the app, and a build without accounts has it switched off (`/androidApp/AGENTS.md`).
  - `PendingGoogleAnswer` (a Koin `single`) ends an attempt once: by the answer, by the asked Activity coming back (also when it was already away as the attempt began) or being destroyed (`ForegroundActivity.show`, called within Android's own callback, so an answer offered before wins), or after 5 minutes. **The wait must always end**: it holds the call queue and cannot be cancelled. Never decide its end by a race of coroutines.
  - `ForegroundActivity` supplies the Activity; it is a Koin `single` created at start, because it must see the first one. That is also so in a build with the release switch off (accepted: it only remembers the Activity, no UI, no I/O).
  - State and nonce live in memory only: if the process ends while the tab is open, the late answer is dropped and the teacher taps again. With "Don't keep activities" every sign-in ends as cancelled.
  - Never log an address, state, nonce, token or answer. The classes that hold them are no data classes, whose text would quote them.
- Web: `JsAccountGateway` asks Google with `askGoogle` (below) and gives Firebase the ID token: `signInWithCredential`, `reauthenticateWithCredential`, `linkWithCredential`. It never uses Firebase's own page. **Nothing of ours may suspend, delay or change dispatcher between the click and `askGoogle`**, which opens the window.
  - Creating the gateway loads the script (`google-signin-app.js`, which puts the function on `window.gradingScaleGoogle`): `index.html` must not name it, as that is in every build and the file only in one with accounts. A click before it is loaded says "no internet connection" and loads it again (that a second load works was seen in Chromium only).
  - To confirm or add, the user is read before the window opens. If another one is signed in when the answer comes (a second browser tab), nothing is sent.
- `accountProviderOf`: Google wins over a password. Google with the address of a password account signs in to the same uid; a confirmed password is kept, one that was never confirmed is removed without a word (the sign-in screen's refused-password text says so, #104). `account-exists-with-different-credential` becomes `EmailHasOtherSignIn`; the pending Google credential is not kept (the way to connect it is `addGoogle`, below).
- `SdkFailureCodes.providerErrorOf` never gives an error about a password. `SdkFailure.email` is never logged.
- Traps:
  - Android: without a network the tab would only show the browser's error page, so `BrowserGoogleSignIn` looks for one before. A network without internet access opens the tab all the same.
  - `redirect_uri_mismatch` shows on Google's page only. The app hears nothing of it and waits until the teacher closes the window or the tab.
  - Android: no browser is `browser-not-opened`. Only the classes have tests; the tab, the Activity and the way back need a device.
  - A development emulator reaches the web app of this computer after `adb reverse tcp:8099 tcp:8099`; `10.0.2.2` is no address that Google knows.
  - `default_web_client_id` is read by name. Release builds shrink resources, so `androidApp/src/main/res/raw/google_client_keep.xml` keeps it: without that file a release has no Google button. A new text read by name needs a line there.

## Confirm the sign-in, delete the account (#123)
- `AccountService.confirmSignIn` and `deleteAccount`, called by the deletion use cases in `:core:usecases:impl` (`entities/usecases/account`), which the delete window of `:feature:account:impl` starts. `SdkAccountDeletion` (Android, iOS, web) and `RestAccountDeletion` (desktop) hold the logic. The order marker → online data → account is the caller's.
- Confirming is a reauthentication, never a sign-in, which would take over the session. After "mismatch", "no such user", "disabled" or "invalid credential" the own token is renewed before anything is concluded: with Google these can be about the account that was chosen, the web and iOS SDKs call a deleted own user a mismatch too, and with email enumeration protection a deleted account looks like a wrong password. Only the own token ends the session; if its renewal fails (offline), that error is the answer.
- Gone only on proof: the deletion succeeded, `USER_NOT_FOUND` (desktop), `user-not-found` (Android, iOS) or Android's code-less `INVALID_REFRESH_TOKEN` (`deletionFailure`, only in the GitLive gateway). `TOKEN_EXPIRED` / `user-token-expired` also means "revoked" (password changed elsewhere): it and the other session-ending codes give `Unclear(SessionExpired)`, `user-disabled` gives `Refused`, and the session is `SignInExpired`. The web SDK has one code for "gone" and "revoked", so on web an account deleted elsewhere is always `Unclear`. An unknown answer is `Unclear`, never "still there".
- `AccountGateway.delete` takes the uid and compares it right before the SDK call: another browser tab can switch the user while the marker is written.
- If the SDK fails to sign a deleted user out, `SdkAccountState` hides that user (`deletedUid`) for the rest of the run. After a restart it is `SignedIn` until the next token, which ends it as expired.
- `SdkAccountState.delete` clears the marker before the request and publishes nothing until the answer: a kill reads as signed out, and nobody sees `SignedOut` for an account that may exist or `SignInExpired` for one that is gone.
- Desktop deletion does not use the token renewal of the service, which would show a deleted account as expired. A deletion counts as a sign-out (`AccountState.generation`): a browser sign-in or any other call which began before it is dropped. `confirmSignIn(SignInProof.Google)` on desktop goes through the sign-in page with `confirm=1`: only a token of the same uid confirms and renews the stored one; anything else is `OtherAccount`, after the own token was renewed to rule out that the own account is gone.
- Web (10.7.1): `reauthenticateWithCredential` sends `autoCreate: false`, as Android and iOS do, so choosing a Google account without a user should leave none on the server. The Auth emulator ignores that field and keeps an empty one; the real server is not checked. This SDK build does not sign a disabled or deleted user out by itself, newer ones do; both are handled.

## Is the account still there? (#121)
- `AccountService.loginState(uid)` (`SdkLoginState`, `RestLoginState`) answers `Gone` only for "no such user" from the server, sends nothing for another uid and does not touch the session (the SDK may drop its user by itself). Web never says `Gone`.
- **`INVALID_REFRESH_TOKEN` alone is `Unclear`**, unlike in `deletionFailure`: Android gives it for a deleted account (#101) but it can also mean "revoked". Its next `reload` says `ERROR_USER_NOT_FOUND`. So before a rejected call expires the session, `SdkCalls` reloads once: afterwards the SDK has no user left to ask about. iOS drops the user at once; then the rejected call's own code counts.
- That proof is kept in memory (`goneUid`) until the next sign-in. Known limit: with an ID token older than an hour the reload has to renew it first, and the Auth emulator then answers `INVALID_REFRESH_TOKEN` again (the real server documents `USER_NOT_FOUND`, not checked, #100): the app shows "Sign in again".

## Ways to sign in (#104, `AccountSignInMethods`)
- `SdkSignInMethods` (Android, iOS, web) and `RestSignInMethods` (desktop) read, add and remove them. A change names the uid the screen shows and sends nothing for another one (a second browser tab can switch the user). The uid never changes, and each change also updates `Account.provider` (Google wins) and what is stored about it.
- Nothing is added while the address is unconfirmed (`EmailNotConfirmed`): the database rules refuse a password sign-in with an unconfirmed address, and "Google wins" would hide that from the app.
- A password is only added for the account's own address (architecture §13.5). Never add a way to type another address here.
- Adding and removing a password asks the server first: `updatePassword` would replace one that another device added, and a removal never takes the last way. Adding what is there, or removing what is not, is a success.
- Add a password with `updatePassword`, not `linkWithCredential`: the SDKs link through sign-up, which the Auth emulator answers with `email-already-in-use` for the account's own address.
- **Android must not call `unlink("password")`:** auth 24.2.0 sends `deleteAttribute` EMAIL and PASSWORD, so the account loses its email. `RemovePasswordRequest` sends `deleteProvider: ["password"]` with its own request instead. Web's and desktop's do the same; what iOS sends is not checked (#280).
- A device test points the Android account app at the Auth emulator by setting `accountAuthEmulator` in `AccountAuth.kt` (never committed, `NativeAuthAccessorTest`), not by calling `useEmulator` itself: that request does not go through the SDK. The anonymous session is the default app and needs its own `useEmulator`. Web's follows `useEmulator`; desktop has no emulator setting: its requests use the two addresses in `AuthRestApi`, patch both.
- That request sends the API key without the `X-Android-Package` and `X-Android-Cert` headers: a key restricted to the Android app would answer 403 (check with #100 before restricting it).
- A linked Google account may have another address than the account; `SignInMethod.email` carries it. One that belongs to another account is `UsedByAnotherAccount`.
- `requires-recent-login` (REST: `CREDENTIAL_TOO_OLD_LOGIN_AGAIN`) is `NeedsFreshSignIn`: the screen confirms with `confirmSignIn` and tries again.
- Web `addGoogle` opens Google's window: nothing may suspend before it, as for signing in.
- Desktop adds no Google (`canAddGoogle` false): the sign-in page only signs in. It removes it like any other way.
- The Auth emulator of older firebase-tools removes the account's email when the password is removed with `deleteProvider` (firebase-tools issue 10517); the real server keeps it.
- Adding and removing a password are not checked against the real project (#100), also not whether a removal revokes the stored sign-in.

## Development builds change only test accounts (#374)
- `TestAccountsOnly` stands in front of both services in a development build: every `provideAccountService` ends with `onlyTestAccounts()` (`AccountServiceGuardTest` reads the sources), and production gets the service itself. The sign-ins are shared with production, the database is not.
- Refused with `NotATestAccount` unless the account is on the list (`BuildResources.TEST_ACCOUNTS`, from `GRADINGSCALE_TEST_ACCOUNTS`): `createAccount` and `sendPasswordReset` by the typed address, `confirmSignIn`, `deleteAccount`, `addPassword`, `addGoogle` and `removeSignInMethod` by the signed-in account. Addresses ignore capitals, uids do not, as in `firebase/review/environment.mjs`. An empty list refuses all. **A new call that changes a sign-in needs its check there**: the class passes on what it does not override.
- The deletion use case confirms the sign-in before anything else, so a refused deletion changes nothing. One that another device began removes the development data and then stops at the sign-in, which stays.
- Not refused, whatever the list says: signing in, and `sendConfirmationEmail` for whichever account is signed in. The first Google sign-in with a new address creates a sign-in. Signing in removes name and picture (below), and Google may drop a password that was never confirmed.
- The checks must not suspend: on web they stand between the click and the pop-up.

## Only the email is kept (#279)
- An account stores the email and nothing else about the person (Felix, 2026-12-27). Never add name or picture to `Account`, `SdkUser`, `StoredAccount` or the database.
- Firebase's own Google page brings the picture into the Google entry even when only `email` is asked for (seen on the real project). So the web app, the desktop sign-in page and the Android app ask Google themselves and give Firebase only an ID token without name and picture (below). `GoogleScopeTest` in `:composeApp` holds it: Firebase's page is forbidden in all of `commonMain`, `firebaseAvailable`, `iosMain`, `wasmJsMain`, `androidMain` and `accountWebResources`, also in comments, and `openid email` is the only scope.
- What an account has from before is removed from the Firebase user: after sign-in and `reload`, and on Android, iOS and web also at each auth event of the SDK, so at app start (desktop sends nothing at start). Best effort, repeated at the next occasion. A confirmation with Google is not followed by a removal: it precedes a deletion.
- Web removes it with the REST call `accounts:update` + `deleteAttribute`: the 10.7.1 `updateProfile` sends a null name, which does not remove it. Android: GitLive `updateProfile(null, null)`. iOS: the same call removes nothing on the server (the SDK drops a null).
- That does not touch the copy in the Google entry of `providerData` (server, and the SDKs' stored user on the device): no call edits it. Seen on the real project (2026-12-31): Google's ID token for `openid email` has neither name nor picture; a later sign-in with such a clean token keeps an old picture (the Auth emulator clears it); unlinking Google and linking it again with a clean token clears it, tried only on an account which also has a password. Each sign-in through Firebase's page brings the picture back.
- A desktop or Android ID token issued before a removal can carry the name until it is renewed; the database stores no claims.

## Asking Google without Firebase's page (`composeApp/src/accountWebResources`, #279)
- `askGoogle` (`google-signin.js`) opens `accounts.google.com` with `response_type=id_token` and `scope=openid email`; `google-return.html` takes the answer and hands it over on a `BroadcastChannel`, never over `window.opener`, which Google may cut. The web app (`JsAccountGateway`) and the desktop sign-in page call it. Android has the same rules in Kotlin (`googleRequest`, `readGoogleAnswer`, `checkedIdToken`).
- **Nothing may run asynchronously between the click and `askGoogle`**: it opens an empty window first and computes the address afterwards.
- `isEmailOnlyToken` (`google-signin-request.js`) and Android's `checkedIdToken` refuse a token with `name`, `given_name`, `family_name`, `picture` or `profile`, also an empty one, before Firebase is called. Never loosen it, and never fall back to Firebase's page. It lists forbidden claims, so a new technical claim of Google locks nobody out.
- `nonce` is the SHA-256 of the raw nonce in small hexadecimal digits, the form in Firebase's documentation; Firebase gets the raw one. The real server accepts it, and account and Google entry then have neither name nor picture (one sign-in with a test account, 2026-12-31). The web app itself was walked in headless Chromium against the Auth emulator only.
- A window counts as closed only when it says so **and** the asking page has the focus, both for a second: a cut connection looks like a closed window. The error codes are spelled as the SDK's.
- `composeApp/web-tests/google-answers.json` has the cases for the token and the answer; the Node tests and `testAndroidHostTest` both run them.
- The client id is `googleClientId` in firebase-config.js. Without it the web app has no Google button and the desktop page says that sign-in is not set up. Google sends the answer only to addresses registered on that OAuth client.
- The start of the `state` says who waits for the answer: `web.` a page of this site, `app.` the Android app. The return page passes each on in its own way only and refuses anything else.

## Google sign-in on desktop (`src/jvmMain/…/account/browser`, #105)
- There is no SDK: `BrowserHandOff` listens on 127.0.0.1, opens `<web app>/desktop-signin#port&state&key` (`composeApp/src/accountWebResources`; plus `confirm=1` for a confirmation, in which the page deletes a user which its own sign-in has just created and sends nothing), and the page sends the Firebase refresh token back. `RestAccountService` then refreshes, looks the account up and stores it like a password sign-in. Change the page and these classes together; the code and the encryption have vectors on both sides (`HandOffKeyTest`, `composeApp/web-tests`).
- The page served at `/callback` (`desktop-callback.html`) keeps its script and its en, de and es texts inline, as its policy allows nothing else; `composeApp/web-tests` runs that script.
- The address is `GRADINGSCALE_WEB_APP_URL` (environment variable, else `local.properties`; in development the variable, else `environment.properties`, and only an address of this computer, which production refuses, #374) → `BuildResources.WEB_APP_URL`; `https`, or `http` to this computer. Without it there is no Google button.
- The wait is outside the queue of server calls; the session snapshot is taken before it, so a sign-out or a deletion drops a late answer. It ends after 5 minutes. Whoever claims `PendingHandOff` first wins: the page's answer, `cancelBrowserSignIn` or the timeout.
- The listener takes `POST /complete` only with its own `Host` and `Origin`, the `state` of this attempt and a token which opens with this attempt's key. Wrong answers are refused and the wait goes on. Never log the address, the `state` or a body.
- Threat model: a web page cannot answer, it does not know `state`. A local process which can read the opened address (process list, browser history) can answer first with its own token and sign the app in to its account: accepted, such a process can act as the user anyway. A link from somebody else carries their key; only the teacher stops it, because no app shows that code. The four digits are no secret.
- GNOME (#248) leaves an open Chrome behind the app unless the launch is announced. There `DesktopBrowserOpener` sends an X11 startup notification with the X server's time (`X11LaunchAnnouncer`, JNA) and hands its id to `xdg-open` as `DESKTOP_STARTUP_ID` and `XDG_ACTIVATION_TOKEN`; `Desktop.browse` passes an id which nothing announced, so it is only the fallback. No test reaches a real desktop: check a change with a compositor, for example `mutter --headless --wayland` and an open Chrome. A browser which ignores the id leaves GNOME showing a launch for some seconds. The waiting text still says to switch to the browser.
- Packaged apps need the `jdk.httpserver` module (`composeApp/build.gradle.kts`).
- Not checked against real Google: the page was walked in headless Chromium with an invented Google answer and the Auth emulator only (#279).
- The page's content security policy allows no `apis.google.com`: only the SDK's own pop-up needed it. In Safari and on phones the SDK still tries to load it at start, so the console shows one refusal there; signing in works.

## Desktop account (`src/jvmMain/…/account`)
- `RestAccountService` talks to the Auth REST API with its own Ktor client: no SDK, no logging plugin, never the anonymous identity. Never log a throwable or a server message: both can quote input.
- `AccountState` is the only writer of the session. Except password reset, network calls run one at a time; `signOut` does not wait for them and drops the answers of calls made before it, queued ones too. Only a rejected refresh gives `SignInExpired`; offline, 429 and 5xx change nothing.
- `account.bin` has its own OS key and **no owner-only fallback**: without a keychain the account lasts one run (`survivesRestart = false`). A file which is there but cannot be opened is `SignInExpired(null)`, never "signed out".
- Two app instances are not supported: each keeps its own copy in memory, so the last writer wins and a previous account can come back.

## Desktop anonymous session (`src/jvmMain/…/anonymous`)
- `RestAuthTokenProvider` creates the token machine lazily: startup only reads the stored session and sends nothing. A blank API key gives no gateway, so no request at all.
- `AnonymousVault` stores uid and refresh token (entry `anonymous`); the ID token stays in memory and is renewed within 5 min of expiry. What follows a server answer cannot be cancelled.
- Only a refresh rejected with a code of `AuthRestErrors.REJECTED_REFRESH_CODES` (shared with the account) replaces the user; offline, 429, 5xx and other answers keep it.
- That includes `PROJECT_NUMBER_MISMATCH`: a session made for another Firebase project gets no token. Switching back recovers the uid; deleting `session.bin` gives a new one.
- Developer installs from before the REST client may still hold the SDK's `…FIREBASE_USER` entry; it is neither read nor removed.

## Desktop secret storage (`src/jvmMain/…/secrets`)
- `secrets/` has no Firebase imports; both desktop clients use it. `EncryptedFileSecretStore` keeps an AES-256-GCM JSON map in the app data folder (its name and that of the keychain entries is `BuildConfigs.DATA_NAME`, another one in development, #374): `session.bin` here, `account.bin` for the account.
- Only the random file key goes to the OS: DPAPI on Windows (`session.dpapi`), the login keychain through `/usr/bin/security` on macOS, Secret Service (libsecret via JNA) on Linux. Without one, an owner-only `session.key` file, which is weaker: copying the folder is then enough.
- The file header names where its key is; an existing file is only opened there.
- Only a missing file, bad content or a confirmed missing key starts a new session. Any other failure keeps that run in memory and leaves the file untouched; the decision is made once per process.
- Every keychain call has a 5 s limit, so a first launch with a locked keychain stays on the file fallback for good, and a late unlock gives a throwaway user for that run.

## Depends on / used by
- Depends on `:core:domain`, Napier, Arrow; GitLive `firebase-auth` on Android and iOS; Firebase BoM, `kotlinx-coroutines-play-services` and `androidx.browser` on Android; `jna-platform`, `appdirs`, Ktor (OkHttp) and kotlinx.serialization JSON on desktop.
- Used by `:composeApp`. The token is consumed by `:data:network` through `AuthTokenProvider`.

## Verify
- `./gradlew :data:authFirebase:jvmTest :data:authFirebase:testAndroidHostTest` (`src/commonTest` tests `FirebaseAuthTokenProvider` and the SDK account state machine with its deletion; `src/androidHostTest` the GitLive token machine, its failure mapping and Android's way to Google and back without a device; `src/commonTest` also tests the guard of the test accounts; `src/jvmTest` the secret store and both desktop clients against `FakeAuthServer`). No test may call the real project.
- `LibSecretRoundTripTest` is skipped by default (CI has no keyring); its KDoc says how to run it against a throwaway `gnome-keyring`. Run it after touching the libsecret code.
- `./gradlew :data:authFirebase:compileKotlinWasmJs` — CI does not compile Wasm, and the Wasm test task is disabled.

## Gotchas and open work
- libsecret searches must not match the schema name: on a locked GNOME keyring that finds nothing, which reads as "no key".
- The Windows and macOS keychain calls are only tested against fakes. libsecret is tested with GNOME Keyring only: a provider that hides items while locked would read as "no key" and replace the session. Any DPAPI unwrap error also counts as "no key".
- Neither the account clients nor the desktop anonymous sign-in are checked against the real project (#100). Web was walked against the Auth emulator; the Android SDK behaviour has no automated test and iOS is only compiled.
- SDK limits: the iOS keychain survives uninstall (a reinstall comes back `SignedIn`); on web a server error at app start asks to sign in again. A sign-out during an in-flight sign-in may show a brief `SignedIn`, and if the app or tab dies before the undo the user comes back signed in. If the web CDN script fails to load while a marker exists, web shows `SignInExpired` although nothing expired.
- The two token state machines (GitLive, and `FirebaseAuthTokenProvider`) share no code and differ in their ordering guarantees: a fix to token behaviour usually has to be made in both.
- Without google-services.json and `GOOGLE_SERVICES` the desktop constants are empty strings, only a warning is printed and there is no anonymous token. They are read during configuration, so a task that writes the file is too late for that build.
- The desktop `AnalyticsProvider` only prints; no other platform binds it and no code calls `logEvent`.
- The web SDK (10.7.1, compat) is loaded from the CDN by `/composeApp/src/wasmJsMain/resources/index.html`, not by Gradle.
