# :feature:export:api — opening the export windows

## Purpose
The contract through which `composeApp` shows the export windows (#134). No routes: they are windows, not destinations.

## Public surface
- `EvaluationExportWindowEntry` (`fun interface`): `@Composable invoke(evaluationId, onDismiss)`, "Export results".
- `ClassExportWindowEntry`: `@Composable invoke(classId, onDismiss)`, "Export grades".

Both choose sheet or dialog themselves. Closing them at any time is safe; the KDoc says what still happens then.

## How it works
Bound in `exportFeatureModule` (`impl`). `composeApp` passes them as lambdas to the entries of the rubric and classes features, which do not depend on this module.

## Depends on / used by
- Depends on no project module. Used by `:feature:export:impl` and `:composeApp`.

## Verify
No test source sets. `./gradlew :feature:export:impl:jvmTest :composeApp:jvmTest`.
