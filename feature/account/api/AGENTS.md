# :feature:account:api — entry points of the account screens

## Purpose
The contract `composeApp` uses for accounts (#103), only in a build with the release switch on (#225). No routes: signing in is a window, not a destination.

## Public surface
- `SignInWindowEntry(onDismiss)`: sheet or dialog to sign in, or to sign out for who is signed in. Keep it composed until `onDismiss`: a running call finishes first.
- `AccountButtonEntry(modifier, onClick)`: the button of a title bar.
- `AccountRailItemEntry(modifier, showLabel, onClick)`: the same for a navigation rail; only the label rail shows labels.
- `SignInExpiredNoticeEntry(modifier, onSignInAgain)`: draws nothing, not even the space of `modifier`, unless the sign-in is expired.

## How it works
The sign-in window offers "Export my data" while `LocalExportDataAction` (`:core:ui`) is provided. It does not call `onDismiss` then: whoever provides the action closes the window, as `AccountHost` does.

All are `fun interface`s bound in `accountFeatureModule` (`impl`). No account types leak: the entries follow the session by themselves.

## Gotchas and open work
- While a dismissed sign-in window waits for its call, the host still counts it as open: a tap on the account button does nothing until the call ends, and a failure of that call is not shown. A Google pop-up on web can keep the call open for long. Accepted for now.

## Depends on / used by
- Depends on no project module (`kmp-compose-feature-api` plugin).
- Used by `:feature:account:impl` and `:composeApp` (`AccountHost`).

## Verify
```bash
./gradlew :feature:account:api:compileKotlinJvm :feature:account:api:compileKotlinWasmJs :feature:account:api:ktlintCheck  # exits 0 with violations: read the output
./gradlew :feature:account:impl:jvmTest
```
