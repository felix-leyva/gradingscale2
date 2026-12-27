# :feature:account:api — entry points of the account screens

## Purpose
The contract `composeApp` will use for accounts (#103). No routes: signing in is a window, not a destination.

## Public surface
- `SignInWindowEntry(onDismiss)`: sheet or dialog to sign in. Keep it composed until `onDismiss`: a running call finishes first.
- `AccountButtonEntry(modifier, onClick)`: the button of a title bar.
- `AccountRailItemEntry(modifier, showLabel, onClick)`: the same for a navigation rail; only the label rail shows labels.
- `SignInExpiredNoticeEntry(modifier, onSignInAgain)`: draws nothing unless the sign-in is expired.

## How it works
All are `fun interface`s bound in `accountFeatureModule` (`impl`). No account types leak: the entries follow the session by themselves.

## Gotchas and open work
- While a dismissed sign-in window waits for its call, the host still counts it as open: a tap on the account button does nothing until the call ends, and a failure of that call is not shown. A Google pop-up on web can keep the call open for long. Consider this when linking.

## Depends on / used by
- Depends on no project module (`kmp-compose-feature-api` plugin).
- Used by `:feature:account:impl`. `:composeApp` does not depend on it yet (see `../AGENTS.md`).

## Verify
```bash
./gradlew :feature:account:api:compileKotlinJvm :feature:account:api:compileKotlinWasmJs :feature:account:api:ktlintCheck  # exits 0 with violations: read the output
./gradlew :feature:account:impl:jvmTest
```
