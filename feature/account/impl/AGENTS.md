# :feature:account:impl — signing in, the account panel, deleting the account, "What sync changed"

## Purpose
The account screens (#103): the sign-in window (email, Google), the ways to sign in to one account (#104), the account sheet or side panel (#121), deleting the account (#123), the mark on the gear and the row in the settings (#446), the "sign-in expired" notice and the screens of the first sync (#120); and the list "What sync changed" (#122).

## Public surface
- `accountFeatureModule` (Koin): the only public symbol; binds the entries of `:feature:account:api`. Needs an `AccountService`, `SyncNotices`, `SyncService`, a `SyncSetup`, a `SyncServer` (only `isConfigured`), `GetSyncWordUseCase`, `ShowSnackbarUseCase`, a `DispatcherProvider`, `AccountDeletionServer`, `AccountShares`, `AccountDeletionDao`, `LocalDataDao` (only to read whether a removal was committed), `AccountDevices` and the use cases of `usecases.account`. It is loaded in releases too: nothing in it may be created at start. Everything else is `internal`.

## How it works
Code in `src/commonMain/kotlin/de/felixlf/gradingscale2/`: logic in `entities/features/account/`, Compose and ViewModels in `features/account/`, DI in `feature/account/di/`. All models are pure Kotlin. Signing out goes through `SignOutUseCase`, never `AccountService.signOut`: it waits for a running deletion.
- `SignInUIModelImpl`: the first step comes from the first session that is not `Restoring` (`SignInStart`); later session changes do not move the form. While sync is paused with `SIGN_IN_EXPIRED` and the session still says signed in, the window starts as for an expired one, and a completed sign-in calls `syncNow`: the same account again does not change the session, so nothing else would end the pause early. Steps are typed (`SignInStep`), errors too (`SignInError`); texts belong to the screens.
- While a call runs, `isBusy` stays true until all of it is done (create includes the confirmation mail) and all commands, typing too, are ignored. `Finished` is queued before busy ends. A screen must not dispose the model while busy, or the call is cancelled.
- `SignInUIEvent.Finished` is sent at most once, after a completed sign-in.
- `SignInStep.SignedIn` holds only what a sign-in has to say: the address and "Done". A completed sign-in lands there only when Google was asked for one account and another was chosen (`SignInNotice.OtherAccount`). Everything about the account itself is in the panel. Signed out, the providers step links "My shared items" where the host offers it.
- `AccountPanelEntryImpl` is a class, not a lambda in the module like the other entries: with ten parameters or more a composable lambda does not compile for Wasm (it does for the JVM). It has nine now; one more must not break it.
- `AccountError.NotATestAccount` (#374) comes only in development builds, so its text is English only and is not translated.
- Never claim a mail was sent unless it was (`ConfirmationMail`). A sentence which sends the teacher to such a mail names the junk or spam folder, or is shown with one that does, in every language: Firebase's sender lands there (#482; own sender #481). `SessionExpired` / `NotSignedIn` go back to the email form.
- The password only travels in a command (not a data class). Never put it in state, events or logs.
- New passwords need 8 characters here; the server alone accepts 6.
- `WindowDismissal` (both windows): a dismiss hides a window at once but is answered only when nothing is running, exactly once.
- Every step with a title uses `StepColumn`: its `screenReaderTitle()` is what TalkBack reads when the step appears (#294, `AccountWindowsScreenReaderTest`). The titles of "What sync changed" and of the set-aside grades use it too; beside a rail those two are in a `SidePanel`, where it is only a heading, and the question "Delete these grades?" (`ConfirmContent`) does not take the focus yet.
- The providers step and the create-account step say that an account needs 18 (`AgeNotice`, #135) and link to the privacy policy (`PrivacyPolicyLink` of `:core:ui`). Both need it: an expired password session opens on the email form, and "Use another address" leads straight to creating. A new step that can make an account needs the two as well.
- `SignInContent` picks one stateless body per step. The password lives in a plain `TextFieldState`, new for every step: never `rememberTextFieldState`, which is saved.
- Google: `SignInUIState.canUseGoogle` comes once from the port; without it neither the button, the "same way" note nor "Other ways to sign in" is shown. There is no Apple button.
- `ContinueWithGoogle` must reach the port within the click, or a browser blocks the pop-up: no `delay`, network call or dispatcher change before it (the scope is main-immediate).
- Desktop: while the port publishes `browserSignIn`, `SignInContent` shows only `BrowserWaitStep` (the code, the page again, cancel). `SignInCommand.Browser` is taken while busy. Closing the window cancels the wait, also one which starts after the close.
- Google errors stay on the providers step, also `SessionExpired` / `NotSignedIn`; a closed dialog shows nothing. "Not now" works while the dialog is open.
- The email forms lead back to the providers, because an account may have become a Google one on another device. For that reason a refused password names Google where Google works. For the same reason a device in `CheckInbox` finishes on `reload`, and no text may imply that an account has a password. A Google sign-in removes a password that was never confirmed (#104).
- Opening the sign-in window signed in, and a completed sign-in (not a new account), first ask `UnfinishedDeletionCheck` (15 s at most each for resume and answer, longer than the delete window, so that a deletion of another device is not missed here; the marker gets 12 s of the answer's 15 s, or a silent server would also lose what the record says). A half-deleted account leads to the delete window, also before a confirmation mail. Data left by another account does not, or nobody could sign out.
- `AccountStatusUIModelImpl` also reads the deletion record: `DeletionOpen` comes before all other states. It uses `getOpenDeletion` of `:core:domain`, never the raw record: one that only repeats the clear-up of old copies after a removal is no deletion, so the notice goes with the removal although the record stays. `Restoring` is not `SignedOut`, so a signed-in teacher is never asked to sign in.

### Sync state on the gear, in the settings and in the notice (`status/`, #121)
- One mark at a time (`syncMarkOf`): open deletion or account gone on the server, expired, too old, email not confirmed, then something to look at (`SyncChange.isToLookAt`), offline or paused, syncing, synced. Unreadable notices never give "synced"; sync `Off` shows no mark and reads no notices.
- `SyncPause.ACCOUNT_DELETED` without a deletion record is "not deleted yet" with "Finish deleting", never "was deleted": nobody knows how far it got. A `SIGN_IN_EXPIRED` pause counts as expired before the session says so.
- The expired and update cards name the waiting changes.
- A paused sync moves nothing while `SyncSetup` stays `SettingUp`. Where the notice has a card for the pause (`PauseCard`: app too old, sign-in expired, account gone), the first-sync card and progress window (`setup/`) hide, so none claims progress next to it; for the other pauses they stay, as only the row in the settings says why. `PauseCard.of` is the one list: the notice, the mark and `setup/` read it.
- `announcement/SignInAnnouncement` is one `single` outside the ViewModels (several ViewModels would each say it). Due after `SignedOut` or `SignInExpired` turned into `SignedIn`, said when `SyncSetup` is `Done` and the sync word is `Synced`; a restored session is never announced.

### Account panel (`panel/`, #121; screens v2 06 and 13, v1 06, 10, 11)
- The row in the settings (`AccountSettingsRowEntry`) leads here. The model waits for the first session which is not `Restoring` (the panel comes back before it after a restart) and then decides whether the panel is the right window: restoring, signed out, an unconfirmed address or an own deletion record send `OpenSignIn` and nothing is drawn. It does not wait for the server, so it opens at once offline; the shared count, the ways to sign in and the check for a deletion of another device arrive later, and a silent server just leaves them out.
- One state card (`panelStateCardOf`), worst first: deletion not finished, expired, app too old, address not confirmed, terms for students' data not accepted, first sync not set up, offline, paused, syncing, synced. "Synced" is never said while there is something to look at or the list cannot be read; the amber look card stands beside the state card (offline) or in place of "synced". Its sentence about another device shows only if it is true for every line.
- Terms for students' data (#476): `TermsNotAccepted` has no "Sync now", and "Read the terms" only closes the panel, because their window comes back when an account window closes. After "Replace it with my account" (`AcceptTerms.after`) the card is `NotStarted`: closing then brings the question about the other data, not the terms. The row with the terms (`PanelRows`) is always there, also expired, and opens the page `student-data-terms.html` (`/composeApp`) in the app's language, like `StudentDataTermsLink` in the window.
- Devices and changes show only while the data on this device belongs to the session's account (`PanelContents`): a sign-out which keeps the data keeps the other account's list of devices too. An expired session without an account counts as the owner's.
- A sign-out which fails after the session has ended closes the panel; there is nothing left to show the failure on. A removal then says instead that the data is still here (`SignOutStep.DataKept`).
- Beside a rail the buttons stand side by side and to the left (screens v1 11, 18), in the sheet stacked.
- Expired: no ways to sign in, no "Sync now", no delete link. Deletion not finished: no "Sync now", no delete link; the card leads to the delete window.
- Devices: this one first ("This phone · name"), also before its entry is read, always "now". Others keep the order of `AccountDevices`; a time in the future reads "now". Relative times come from `agoText`, as in the first sync.
- "Sync now" also calls `SyncSetup.retry()` while the first sync is not set up (its question then shows once the panel closes). It spins until the round it can see has ended; where none starts, for a few seconds.
- Signing out asks first (`PanelSignOutRun`, `SignOutOfDeviceUseCase`; "Keep" preselected). "Remove" is offered only where it can work (`SignOutOffer`: this account's data, no open deletion; unreadable = no). The weighted calculator is named beside the choice, always.
- The first call of a removal already removes when nothing would be lost. So before **every** removal call the model sends `LeaveScreens` and goes on only for `ScreensLeft` (screens left, `ModalMotion.awaitRest()` true, window not dismissed). It passes an empty `SignOutLoss` first; after `MayLose` only the button of that question passes on the loss it named, and a larger one asks again.
- A dismiss during the call hides the window until the call ends. If there is something to read (`PanelSignOut.reopensWindow`) it comes back, otherwise it closes.
- `AccountDeleted` is only the marker, so `AskWhetherAccountIsGoneUseCase` is asked before the answer: gone or still there lead to the delete window (`OpenDeletion`), unclear offers only to keep the data. A window closed meanwhile comes back instead of opening another one, unless the account is gone (the host then asks by itself).
- An unanswered question about an account deleted elsewhere opens the delete window instead of the panel, also signed out: the red mark on the gear and the row in the settings lead there. Not beside another account.
- Opening asks for a round (a new device rings nobody), and what had no answer offline (shared count, ways to sign in) is asked again when sync leaves `Offline`.
- Every link answers once and replaces the panel; "Update" does not.

### Ways to sign in (`methods/`, #104)
- Two ways in: `SignInMethodsWindow` (from the panel, starts at the list), and inside the sign-in window after a sign-in that leaves a way to add (`SignInUIEvent.ShowSignInMethods` swaps the body, and the window then waits for this model's calls before it closes). `SignInMethodsViewModel` is created only then. `SignInMethodsPane` is the body of both; "open the page again" and "cancel" of the browser wait are its model's `SignInMethodsCommand.Browser`.
- `SignInStep.AlreadyHasAccount`: a new account with a taken address (where Google works), or Google refused for an address with a password. The step keeps the address; signing in from it leads on to adding the other way (`wayToAdd`). No password is kept between steps: it is typed again. Without Google, a taken address stays on the form with its error.
- `SignInMethodRow` decides what can be tapped. A way is removable only if one that works on this device stays. Google is added only where `canAddGoogle` (not on desktop).
- `ContinueWithGoogle`'s rule holds for `AddGoogle` and `ConfirmWithGoogle`: nothing may suspend before the call.
- After `NeedsFreshSignIn` the teacher confirms and then taps the change again; nothing is repeated for them.
- Every change names the uid whose ways were read. `NotSignedIn` then takes the list off the screen: another browser tab can have signed in somebody else.
- "Forgot password?" from `AlreadyHasAccount` leads to the plain sign-in, which no longer offers to add Google; "Ways to sign in" of the panel still does.
- A removal that answers with the old list (Android, when its reload fails) is read again.

### "What sync changed" (`syncchanges/`, #122)
- One line per `SyncChange`. "OK" and "OK to all" send the ids that are drawn, never those of the moment of the tap. "OK to all" is narrower (`rememberIdsToConfirm`): the list as first read counts as a whole, an entry which arrives later only once its line was on screen, so none is confirmed unseen above a teacher at the bottom (composition is no proof: a lazy list composes lines it never draws). Grades set aside stay, quieter and without "OK"; grades left without a level (`LevelsGone`, #310) have only "OK", and with a merge of the same rubric they are its line; a deleted grade scale (`ScaleGone`, #321) has only "OK" and is always a line of its own, with one text for a rubric that can get another scale and one for a locked rubric (`isScaleLocked`); a refused change has no "OK", only "Try again" and "Send report". Writes are not cancelled by closing the window.
- **Names of pupils** are on screen only: never in state `toString`, item keys (lazy lists save them), logs or the report. `SyncReportMail` takes the collection, the code and the app version, nothing else; if no mail app opens, the address is shown.
- A pupil is never "could not be uploaded" by name alone: refused changes say what the thing is (`thingPhrase`).
- "The other changes were synced" only when sync is `Synced` and no second change is refused.
- The other device is its stored name, else "another device"; this one is always "this device".
- The ways in are in the panel: the card "things to look at" (`Look`), or, once all is seen, a plain row while the list is not empty.

#### Grades set aside (screen v2 15)
- A rubric that is back (#407) has "Open rubric" (`onOpenRubric`, as from the set-aside grades), a class "Open class". Its text says "It was deleted, but …" (`DeletedWhere.UNKNOWN`) when this device does not know where: never say "on this device" then, a third device may have deleted it. For the same reason the look card does not call it an edit of both. Classes and rubrics have strings of their own (`sync_changes_class_*`, `sync_changes_rubric_*`), also where the English is the same: in German a rubric is neuter ("das Raster") and a class feminine.
- "See the grades" (also on a confirmed line: it is the only way to them) shows the grades in the place of the list, in the same sheet or panel; no second window. "Keep for later", Back and a click outside close the window; "Open rubric" goes through `onOpenRubric`.
- A deletion is asked for in the same place (`ConfirmContent`), names the grades that were drawn and is not cancelled by closing the window. It goes back to the grades at once. A new grade gives the list a new notice id: the list is then found by its rubric, redraws, and the question is taken back (`SetAsideSelection`).
- Saved over a rotation or restart: notice ids only, never names, grades or rubric names.
- "Delete" of that question is disabled for 500 ms each time it appears, also after a restore (`rememberIsConfirmArmed`): it lies under the finger, and a double tap would delete.
- The texts, those of the list's line too, say "could no longer be graded" (past: a criterion can become gradable again, the set-aside grades do not come back), and name no device as the cause (the screen says "on this or another device"): the engine also sets grades aside when the criterion was removed here or split into subcriteria, or when the evaluation got another rubric (#427; the list then names the old one), so none may say that it is gone or that only another device changed it.
- A card shows the pupil, the criterion with the written descriptor (each in its own text; a blank criterion name counts as unknown; never cut off, since no other screen shows them), and the level (with the percentage as it was typed, if one was; it does not follow the chosen decimals, #398, "?" if damaged); the evaluation too if the grades come from more than one.

### Deleting the account (`delete/`, #123)
- `DeletionOffers` decides what to ask: new deletion, unfinished one, sign-in lost, data left, or nothing (the window closes). Order and safety are in `:core:usecases:impl`; this module only chooses words.
- Shared items (#138): the box (`SharesOffer`) is there only with sharing configured and something shared; it is read before any tap. No answer within 5 s is its own wording, never "nothing shared". Ticked unless the stored choice says keep. No box sends `Stop` with nothing, never `Keep`, so an item found later is asked about. After the online part there is no box and the settled choice is sent. `SharesToConfirm` shows the new number and waits for a tap.
- The window only spins while it opens, so a silent server gets 3 s for the deletion marker and then 5 s for the list of shares (`DeletionOffers`). The patience for the marker goes into the use case: the outer 15 s would also lose what the device's record says. A deletion known only from a marker that was not read in time shows as a new one; a tap asks the server again with the request limits, and writes have no extra limit.
- `Finish.canCancel` is null when the marker was not read and the record alone cannot tell: no "Cancel deletion", and the body without "cannot be undone". A failed call that nobody can explain keeps only "cannot be undone" where that was already known.
- "Nothing has changed" is said only for `DeleteAccountProblem.NotStarted`. A closed Google dialog shows nothing.
- Data on this device is removed only for a tap in a window that is still open, with counts just read, after `leaveScreens`. Closed during the calls or while the screens close: the account is deleted, the data stays and the notice asks again with new counts. "Keep" closes no screens. A sheet reports a dismissal only after sliding out, so `DeleteAccountWindow` waits for `ModalMotion.awaitRest()` before `ScreensLeft` (`DeleteAccountWindowClosingTest`). If the sheet does not come to rest it sends `MayBeClosing`: nothing is removed and the window asks again.
- Counts stand in the sentence about the online copy only if the data belongs to this account, else in "Remove it from this device too". `countsText` lists the teacher's own grade scales first (#379), as the first sync's cards do.
- The weighted calculator is not synced and is in no count, so wherever a removal is offered a sentence names it (#405); the retry after a failed removal does not repeat it.
- A refused proof of a new deletion while the record cannot be read stays on "Delete your account?", without "nothing has changed": neither is known.
- Data left by an earlier account while another one is signed in or expired (`OtherSession`): never "your account was deleted". The own deletion is then offered on the last step, not opened, because the notice leads here too.
- "The account is already deleted" is the teacher's word; the expired sign-in is then signed out, or the app would ask for it for ever.
- "Sign out" next to the password of an unfinished deletion is the way out for a forgotten password: a reset needs a signed-out window.

### Account deleted on another device (v2 10, #121)
- The step `DeletedElsewhere` of the delete window, for a record with `isDeletedElsewhere`. The app opens it by itself (`AccountHost`), so "Keep" is chosen, choosing removes nothing, and "Remove" names the counts, the calculator and data of the previous app before the tap. Unreadable: only "Continue", which keeps.
- What is left of the own sign-in is ended when the window opens; beside another account it is the question about earlier data (`LocalData`).
- "Sign in again" is not drawn but needed: a completed sign-in is what takes a wrong "deleted" back.

### First sync (`setup/`, #120)
- `SyncSetup.state` alone does not say what to show: the model keeps what this sign-in has shown and answered (`FirstSyncMemory`, new after `Off` and `WaitsForEmail`); `firstSyncStep` turns both into the step.
- "Cancel", "Go back", back and the scrim before an answer is sent are `SignOutUseCase`: nothing was written. After sending, or while signing out, a dismissal never signs out and the window comes back: nothing may be edited while the data is replaced.
- An answer is the question as it was when tapped (`answering`), never a newer one which arrived under the closing window, and is sent only after `leaveScreens` and `ModalMotion.awaitRest()`, as for a deletion. `AskedAgain` shows the question again with the default choice.
- **The terms for students' data** (`FirstSyncStep.StudentDataTerms`, #476) are a question of the engine before an account syncs for the first time. They have no sign-out: "Not now", back and the scrim keep the teacher signed in without sync (`afterNotNow`). While the screens close this takes the acceptance back; once it is sent, the window comes back instead.
- After "Replace it with my account" the engine asks for the terms with the replacement in `after`, and accepting carries it out. So the terms show only with `isReplaceConfirmed`, which is set by the engine's `AnotherQuestion` and never by selecting the card; without it the question about the other account's data shows again. "Not now" and every new question about that data take it back.
- A question that was put off ("Not now", or "Close" on "Nothing was changed") shows again when an account window closes (`AccountWindowOpen`), after the next sign-in and after a restart, not when the settings close.
- "Nothing was changed" is held until a tap although the engine retries, and goes only when the engine gets further (a question, the first sync); "Try again" keeps it until then, busy while the engine looks. Sync never asks in the middle of work.
- Progress: at once after an answer; for an upload by itself only after 1 s; never after a restart; never for a download by itself, which has the card.
- After a restart during a download the engine reports `Combine` with unknown totals: the card shows then too, if the list is empty.
- Known limit: after a restart during an upload to a new account the totals are unknown, so a teacher with rubrics but no evaluations sees "Getting your data" on the empty evaluations list until the totals are known.
- The card for a new device needs: signed out, a sync server, no class, student or evaluation, no owner of the data, and no rubric but the untouched example of a new install (`HasOnlyUntouchedExample`, #395). Unreadable counts as data. The screen itself only says whether its list is empty.

## Depends on / used by
- Depends on: `:feature:account:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`.
- Used by: `:composeApp`, behind the release switch (see `../AGENTS.md`).

## Verify
`src/commonTest` (UI models, Koin graph; `FakeAccountService` records calls, its `gate` holds them) and `src/jvmTest` (Compose UI tests: masking, busy, dismissal, mark, row and notice semantics).
```bash
./gradlew :feature:account:impl:jvmTest :feature:account:impl:testAndroidHostTest
./gradlew :feature:account:impl:ktlintCheck :feature:account:impl:compileKotlinWasmJs  # ktlintCheck exits 0 with violations: read the output
# Renders are opt-in (the *PreviewRenderTest classes); run them one class at a time, or the test process runs out of memory
PREVIEW_OUTPUT_DIR=/tmp/renders ./gradlew :feature:account:impl:jvmTest --tests '*PreviewRenderTest' --rerun
```

## Gotchas and open work
- Known limit: if the SDK fails to forget a deleted user and the app restarts before the data on this device was decided, that user is `SignedIn` until the next token. Until then the notice says "Your account is not deleted yet" and the window offers to delete it, although it is gone (see `:data:authFirebase`).
- The banner drawn in v1 01 is not built (no reminders to sign in), and "What is stored" has no target yet.
- If the process ends between a completed sign-in and the end of its window, the restored window shows the signed-in step.
- "Sync now" and the panel's cards are not checked on a device yet (#121).
- Known limit: on the web nobody can tell "gone" from "revoked", so v2 10 never comes there; nor if the app stops between the expiry and the stored question. The card then says "Sign in again".
- Open: Google on iPhone (#102); Apple (deferred). Not checked against the real project: #100.
