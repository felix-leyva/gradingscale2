# :feature:account:api — entry points of the account screens

## Purpose
The contract `composeApp` uses for accounts (#103), only in a build with the release switch on (#225). No routes: signing in is a window, not a destination.

## Public surface
- `SignInWindowEntry(onDismiss, onDeleteAccount, onMySharedItems)`: sheet or dialog to sign in. Keep it composed until `onDismiss`: a running call finishes first. It ends with exactly one of the three callbacks; a null `onMySharedItems` offers no link.
- `AccountPanelEntry(railWidth, onDismiss, onSignInAgain, onDeleteAccount, onShowSyncChanges, onSignInMethods, onMySharedItems, onUpdate, leaveScreens)` (#121): the account sheet, or a panel beside a rail. It calls `onSignInAgain` at once where the sign-in window belongs. The host decides what a null callback hides (sharing, app stores) and replaces the panel on every other one. Its sign-out removes the data on this device only after `leaveScreens` returned.
- `SignInMethodsWindowEntry(onDismiss)` (#104): the ways to sign in as a window of its own.
- `SyncChangesWindowEntry(railWidth, onDismiss, onOpenRubric, onOpenClass)` (#122): the list "What sync changed"; a panel beside a rail of `railWidth`, a sheet when it is null. The host closes the window before it follows one of the two `onOpen` callbacks.
- `DeleteAccountWindowEntry(onDismiss, onSignIn, leaveScreens)` (#123): sheet or dialog to delete the account, to finish that, or to decide about the data it left. Same rule. The data goes only after `leaveScreens` returned.
- `AccountWarningMarkEntry()` (#446): the mark on the gear of the settings; draws nothing where nothing about the account waits for the teacher.
- `AccountSettingsRowEntry(onClick)` (#446): "Account and sync" with its state in words, for the settings, which know nothing of accounts.
- `SignInExpiredNoticeEntry(modifier, onSignInAgain, onFinishDeletion, onUpdate)`: the one card of the lists. A deletion that is not finished comes before an expired sign-in, that before a too old app (#121); otherwise it draws nothing, not even the space of `modifier`. `onUpdate` is null where the app cannot lead to an update; the card then has no button.
- `SignInAnnouncementEntry()` (#121): suspends for ever; says once per sign-in made in this run, with a snackbar, that the device is in sync. The host runs it as long as the app is on screen.
- `FirstSyncWindowEntry(isAllowed, isAccountWindowOpen, leaveScreens, onShowingChange)` (#120): keep it composed all the time, its model must see the sign-in happen. It shows the question, the other account's data and the progress on its own, only while `isAllowed`, and `onShowingChange` says whether it does, so that the host opens nothing over it. An answer goes to the engine only after `leaveScreens` returned. `isAccountWindowOpen` is not the opposite of `isAllowed`: a question that was put off shows again after an account window has closed, not after the settings.
- `FirstSyncNoticeEntry(modifier, isListEmpty, onSignIn, content)`: the cards of a new device above `content`, which it always draws; skeleton cards replace `content` while data comes and the list is empty.

## How it works
All are `fun interface`s bound in `accountFeatureModule` (`impl`). No account types leak: the entries follow the session and sync by themselves.

## Gotchas and open work
- No window of the account leads to the settings (#446): the settings lead here, and the gear is always in reach.
- While a dismissed window waits for its call, the host still counts it as open: a tap on the row in the settings closes them and opens nothing until the call ends, and a failure of that call is not shown. A Google pop-up on web can keep the call open for long. Accepted for now.

## Depends on / used by
- Depends on no project module (`kmp-compose-feature-api` plugin).
- Used by `:feature:account:impl` and `:composeApp` (`AccountHost`).

## Verify
```bash
./gradlew :feature:account:api:compileKotlinJvm :feature:account:api:compileKotlinWasmJs :feature:account:api:ktlintCheck  # exits 0 with violations: read the output
./gradlew :feature:account:impl:jvmTest
```
