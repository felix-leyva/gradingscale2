# :feature:rubric:api — navigation keys and screen entries for rubrics and evaluations

## Purpose
The only contract of the rubric feature: what `:composeApp` needs to put rubric, evaluation and grading screens on the back stack and render them.

## Public surface
All in `src/commonMain/kotlin/de/felixlf/gradingscale2/feature/rubric/api/`.
- `CreateRubricRoute` (data object), `EditRubricRoute(rubricId)`, `EvaluationRoute(evaluationId)`, `GradeStudentRoute(evaluationId, studentId)`: `@Serializable` `NavKey`s.
- `RubricListScreenEntry` (declared in `RubricFeatureApi.kt`): `onCreateRubric`, `onOpenRubric`, `onFindShared` (`null`: no card for shared rubrics).
- `CreateRubricScreenEntry`: `onClose`, `onRubricSaved`.
- `EditRubricScreenEntry`: `onBack`, `onOpenRubric` (Duplicate), `onStartGrading(evaluationId, studentId?)`, `newClassWindow`, `shareWindow` (null: no share button).
- `EvaluationListScreenEntry`: `onOpenEvaluation`, `onStartGrading`, `isRubricOpen`, `onNewRubric`, `newClassWindow`.
- `EvaluationScreenEntry`: `onBack`, `onStartGrading`, `editClassWindow`, `exportWindow`.
- `GradeStudentScreenEntry`: `onBack`, `exportWindow` (desktop only).

## How it works
- Each `*ScreenEntry` is a `fun interface` with a `@Composable` `invoke`; `:feature:rubric:impl` binds it in Koin and the app resolves it with `koinInject`.
- Navigation is router-owned: screens only report outcomes, `:composeApp` changes the back stack.
- The two lists (rubrics, evaluations) have entries but no route here: the app shows them as parts of its own destination.
- `newClassWindow` / `editClassWindow` are composables of the classes feature, passed in by the app, so rubric never depends on that feature; `exportWindow(evaluationId, onDismiss)` is the same for the export feature.
- `GradeStudentRoute.studentId` is only the start student: the screen switches students itself and leaves the key unchanged.
- `EvaluationScreenEntry.onBack` also answers a successful "Delete evaluation", `EditRubricScreenEntry.onBack` a successful "Delete rubric" (#399); both can come while the screen is hidden. An `onStartGrading` with a null student (editor only) means the class is empty: open the evaluation instead.

## Depends on / used by
- Depends on no project module; `kmp-compose-feature-api` adds Compose runtime/UI, Navigation 3 and kotlinx.serialization.
- Used by `:feature:rubric:impl` and `:composeApp` (`/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/navigation/`).

## Verify
No test source sets here.
- `./gradlew :feature:rubric:api:compileKotlinJvm :composeApp:jvmTest`
- `./gradlew :feature:rubric:api:ktlintCheck` (exits 0 even with violations: read the output)

## Gotchas and open work
- A new route must be registered in `/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/navigation/NavSavedStateConfiguration.kt`, or the saved back stack cannot be serialized.
- Also check `PartOfRoute.kt` and `EditingRoutes.kt` in that folder when adding or changing a route.
- Changing an entry's `invoke` signature touches the binding in impl, the app's nav entries and the fake entries in `/composeApp/src/jvmTest/kotlin/de/felixlf/gradingscale2/navigation/`.
- Gap to the harness docs: they put `UIState` / `Command` / `UIEvent` in `:api` and want no Compose UI here; in this feature those types are `internal` in impl, and the entries use Compose UI.
