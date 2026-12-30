# :feature:sharing:api — opening the share, report, block and rules windows

## Purpose
The contracts through which `composeApp` offers "Share a copy" on a grade scale or a rubric, "Report or block" on a shared item and the sharing rules on the Import tab.

## Public surface
In `src/commonMain/kotlin/de/felixlf/gradingscale2/feature/sharing/api/`.
- `ShareTarget`: `GradeScale(gradeScaleId)` or `Rubric(rubricId)`, the stored item to copy.
- `ShareWindowEntry` (`fun interface`): `@Composable invoke(target, onDismiss, signInWindow)`, a sheet or dialog. `signInWindow` null offers no "Sign in"; `composeApp` passes null for now, also with accounts switched on.
- `MySharedItemsWindowEntry` (`fun interface`, #121): `@Composable invoke(onDismiss)`, "My shared items" for the account panel and the sign-in window; `composeApp` offers it only where `SharingAvailability` says so.
- `ReportWindowEntry` (`fun interface`): `@Composable invoke(id, type, onDismiss)`; it closes by itself once the report arrived. `composeApp` hands it and the next three to `ImporterScreenEntry` as `ModerationSlots`.
- `ModerationTarget` (#298): the shared item and who shared it (`SharerCode`, name or null), for the next three.
- `ModerationMenuEntry` (`fun interface`): the four actions of "Report or block", anchored where it is composed. It closes itself and tells the choice; it hides and blocks nothing.
- `PersonReportWindowEntry` (`fun interface`): `@Composable invoke(target, onDismiss)`, like the report of an item.
- `BlockQuestionEntry` (`fun interface`): `@Composable invoke(target, onBlock, onDismiss)`; onBlock is the yes, the caller blocks.
- `SharingRulesWindowEntry` (`fun interface`, #298): `@Composable invoke(isReading, onAccepted, onDismiss)`, a sheet or dialog with the sharing rules. `isReading` offers "Close" only; else "Cancel" and "Accept and continue", which stores the acceptance before `onAccepted` (a failed store keeps the window open). Handed to `ImporterScreenEntry` like the report window.

## How it works
- `:feature:sharing:impl` binds the entry as a Koin `single`; `composeApp` hands it, per screen, to the grade scale list and the rubric editor as a plain composable lambda, or null with the release switch off (#225) or without a server for shared items. So `gradescales` and `rubric` know nothing of this module.
- The window closes at once on `onDismiss`; a publish which is still running finishes and reports by snackbar.

## Depends on / used by
- Depends on `:core:domain` (`ShareId`, `SharedType`, `SharerCode`). Used by `:feature:sharing:impl` and `:composeApp`.

## Verify
No test source sets. `./gradlew :feature:sharing:impl:jvmTest :composeApp:jvmTest`.
