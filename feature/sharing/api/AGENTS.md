# :feature:sharing:api — opening the share window

## Purpose
The contract through which `composeApp` offers "Share a copy" on a grade scale or a rubric.

## Public surface
In `src/commonMain/kotlin/de/felixlf/gradingscale2/feature/sharing/api/`.
- `ShareTarget`: `GradeScale(gradeScaleId)` or `Rubric(rubricId)`, the stored item to copy.
- `ShareWindowEntry` (`fun interface`): `@Composable invoke(target, onDismiss, signInWindow)`, a sheet or dialog. `signInWindow` null offers no "Sign in"; `composeApp` passes null for now, also with accounts switched on.

## How it works
- `:feature:sharing:impl` binds the entry as a Koin `single`; `composeApp` hands it, per screen, to the grade scale list and the rubric editor as a plain composable lambda, or null with the release switch off (#225) or without a server for shared items. So `gradescales` and `rubric` know nothing of this module.
- The window closes at once on `onDismiss`; a publish which is still running finishes and reports by snackbar.

## Depends on / used by
- Depends on no project module. Used by `:feature:sharing:impl` and `:composeApp`.

## Verify
No test source sets. `./gradlew :feature:sharing:impl:jvmTest :composeApp:jvmTest`.
