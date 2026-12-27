# :feature:account:impl — signing in

## Purpose
The account screens (#103): the sign-in window (email, Google), the account button, rail item and "sign-in expired" notice.

## Public surface
- `accountFeatureModule` (Koin): the only public symbol; binds the four entries of `:feature:account:api`. Needs an `AccountService` and a `DispatcherProvider`. It is loaded in releases too: nothing in it may be created at start. Everything else is `internal`.

## How it works
Code in `src/commonMain/kotlin/de/felixlf/gradingscale2/`: logic in `entities/features/account/`, Compose and ViewModels in `features/account/`, DI in `feature/account/di/`. Both models are pure Kotlin and use only the `AccountService` port.
- `SignInUIModelImpl`: the first step comes from the first session that is not `Restoring` (`SignInStart`); later session changes do not move the form. Steps are typed (`SignInStep`), errors too (`SignInError`); texts belong to the screens.
- While a call runs, `isBusy` stays true until all of it is done (create includes the confirmation mail) and all commands, typing too, are ignored. `Finished` is queued before busy ends. A screen must not dispose the model while busy, or the call is cancelled.
- `SignInUIEvent.Finished` is sent at most once, after a completed sign-in or sign-out.
- Opened by a teacher who is signed in and confirmed, it shows `SignInStep.SignedIn`: the address and "Sign out". Interim until the account panel (#121). A completed sign-in never lands there. A failed sign-out stays there, whatever the error. Local data is not touched.
- Never claim a mail was sent unless it was (`ConfirmationMail`). `SessionExpired` / `NotSignedIn` go back to the email form.
- The password only travels in a command (not a data class). Never put it in state, events or logs.
- New passwords need 8 characters here; the server alone accepts 6.
- `SignInWindow`: a dismiss hides it at once but calls `onDismiss` only when nothing is running, exactly once.
- `SignInContent` picks one stateless body per step. The password lives in a plain `TextFieldState`, new for every step: never `rememberTextFieldState`, which is saved.
- Google: `SignInUIState.canUseGoogle` comes once from the port; without it neither the button, the "same way" note nor "Other ways to sign in" is shown. There is no Apple button.
- `ContinueWithGoogle` must reach the port within the click, or a browser blocks the pop-up: no `delay`, network call or dispatcher change before it (the scope is main-immediate).
- Desktop: while the port publishes `browserSignIn`, `SignInContent` shows only `BrowserWaitStep` (the code, the page again, cancel). `SignInCommand.Browser` is taken while busy. Closing the window cancels the wait, also one which starts after the close.
- Google errors stay on the providers step, also `SessionExpired` / `NotSignedIn`; a closed dialog shows nothing. "Not now" works while the dialog is open.
- The email forms lead back to the providers, because an account may have become a Google one on another device. For the same reason a device in `CheckInbox` finishes on `reload`, and no text may imply that an account has a password. A Google sign-in removes a password that was never confirmed (#104).
- "Export my data" (#134): `ExportDataLink` on the providers step, `ExportDataRow` on the signed-in step. Both call `LocalExportDataAction` (`:core:ui`), draw nothing without it and are off while busy, because the action closes the window.
- `AccountStatusUIModelImpl`: `Restoring` is not `SignedOut`, so a signed-in teacher is never asked to sign in.

## Depends on / used by
- Depends on: `:feature:account:api`, `:core:domain`, `:core:presentation`, `:core:ui`.
- Used by: `:composeApp`, behind the release switch (see `../AGENTS.md`).

## Verify
`src/commonTest` (UI models, Koin graph; `FakeAccountService` records calls, its `gate` holds them) and `src/jvmTest` (Compose UI tests: masking, busy, dismissal, button and notice semantics).
```bash
./gradlew :feature:account:impl:jvmTest :feature:account:impl:testAndroidHostTest
./gradlew :feature:account:impl:ktlintCheck :feature:account:impl:compileKotlinWasmJs  # ktlintCheck exits 0 with violations: read the output
# Renders are opt-in (AccountPreviewRenderTest)
PREVIEW_OUTPUT_DIR=/tmp/renders ./gradlew :feature:account:impl:jvmTest --tests '*PreviewRenderTest' --rerun
```

## Gotchas and open work
- The banner drawn in v1 01 is not built (no reminders to sign in), and "What is stored" has no target yet.
- If the process ends between a completed sign-in and the end of its window, the restored window shows the signed-in step.
- Open: Google on iPhone (#102); connecting providers and the screen "This email already has an account" (#104, `SignInError.EmailHasOtherSignIn` carries the address); the account panel, and removing the data at sign-out, are #120/#121.
- `SignedIn.survivesRestart = false` is not shown here: it belongs to the account panel (#121).
