# :feature:classes:api — routes and entry points of classes and students

## Purpose
The contract for classes and students: two `NavKey` routes and five composable entries, including two windows that other features open.

## Public surface
- `ClassRoute(classId)`, `AllStudentsRoute`: `@Serializable` routes the phone layout pushes.
- `ClassesScreenEntry(modifier, onOpenClass, onOpenAllStudents, onOpenEvaluation, exportWindow)`: list of classes, the first screen of the part Classes.
- `ClassScreenEntry(classId, modifier, onBack, onOpenClass, onOpenEvaluation, exportWindow)`: one class.
- `AllStudentsScreenEntry(modifier, onBack)`: all students and the open student.
- `NewClassWindowEntry(onCreated(classId), onDismiss)`: New class (empty or copy) for another feature.
- `EditClassWindowEntry(classId, onDismiss)`: name and students of one class in a sheet or dialog; a tap on a student opens them in its place (rename, classes, delete).

## How it works
- All are `fun interface`s bound in `classesFeatureModule` (`impl`). Navigation is owned by `composeApp`: entries only report taps through callbacks.
- `onBack` also answers a successful Archive; `ClassScreenEntry.onOpenClass` answers "Copy to a new class", and `composeApp` replaces the route so Back returns to the list.
- On desktop `ClassesScreenEntry` selects panes inside itself, so it rarely calls `onOpenClass` / `onOpenAllStudents`.
- Both windows choose sheet or dialog themselves. `EditClassWindowEntry` saves every change at once and hosts snackbars while open: the caller must not show them then.
- `exportWindow(classId, onDismiss)` is the "Export grades" window of the export feature, handed in by `composeApp`.
- `composeApp` hands the windows to rubric and evaluation screens as lambdas, so `feature:rubric` does not depend on this feature.

## Depends on / used by
- Depends on: no project modules. The `kmp-compose-feature-api` plugin adds Compose runtime/UI, Navigation 3 and kotlinx.serialization.
- Used by: `:feature:classes:impl` (implements it) and `:composeApp` (injects it through Koin and places it in navigation).

## Verify
No test source sets here. A signature change breaks `impl` and `composeApp`, so compile and test them too.
```bash
./gradlew :feature:classes:api:compileKotlinJvm :feature:classes:api:compileKotlinWasmJs :feature:classes:api:ktlintCheck  # exits 0 with violations: read the output
./gradlew :feature:classes:impl:jvmTest :composeApp:jvmTest
```

## Gotchas and open work
- A new route must also be registered in `/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/navigation/NavSavedStateConfiguration.kt`; see `PartOfRoute.kt` and `EditingRoutes.kt` beside it.
- Entries are wired in `ClassesNavEntries.kt`, `EvaluationNavEntries.kt` and `NavEntryProvider.kt` in that same folder.
- UIState, commands and UIModel interfaces are not here: they are `internal` in `impl`. Part Classes is issue #46.
