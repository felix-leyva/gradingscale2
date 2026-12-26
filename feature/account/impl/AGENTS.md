# :feature:account:impl — signing in

## Purpose
The logic of the account screens (#103): the sign-in window (email) and the state of the account button. No screens, Koin module or `:api` module yet.

## Public surface
None yet: everything is `internal`.

## How it works
Code in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/features/account/`. Both models are pure Kotlin and use only the `AccountService` port.
- `SignInUIModelImpl`: the first step comes from the first session that is not `Restoring` (`SignInStart`); later session changes do not move the form. Steps are typed (`SignInStep`), errors too (`SignInError`); texts belong to the screens.
- While a call runs, `isBusy` stays true until all of it is done (create includes the confirmation mail) and all commands, typing too, are ignored. `Finished` is queued before busy ends. A screen must not dispose the model while busy, or the call is cancelled.
- `SignInUIEvent.Finished` is sent at most once, when there is nothing left to sign in to.
- Never claim a mail was sent unless it was (`ConfirmationMail`). `SessionExpired` / `NotSignedIn` go back to the email form.
- The password only travels in a command (not a data class). Never put it in state, events or logs.
- New passwords need 8 characters here; the server alone accepts 6.
- `AccountStatusUIModelImpl`: `Restoring` is not `SignedOut`, so a signed-in teacher is never asked to sign in.

## Depends on / used by
- Depends on: `:core:domain`, `:core:presentation`.
- Used by: nothing yet.

## Verify
`src/commonTest` (`FakeAccountService` records calls, its `gate` holds them).
```bash
./gradlew :feature:account:impl:jvmTest :feature:account:impl:testAndroidHostTest
./gradlew :feature:account:impl:ktlintCheck :feature:account:impl:compileKotlinWasmJs  # ktlintCheck exits 0 with violations: read the output
```

## Gotchas and open work
- Google and Apple sign-in are #102 and #105; linking providers is #104; the account panel and sign-out are #120/#121.
- `SignedIn.survivesRestart = false` is not shown here: it belongs to the account panel (#121).
