# :feature:export:impl — the export windows

## Purpose
"Export results" (one evaluation, with a preview) and "Export grades" (chosen evaluations of a class in one table) (#134).

## Public surface
- `exportFeatureModule` (Koin): the only public symbol; binds both window entries. Needs `ExportFileSaver` and `TableClipboardExporter` (`:composeApp`). Everything else is `internal`.

## How it works
Code in `src/commonMain/kotlin/de/felixlf/gradingscale2/`: logic in `entities/features/gradeexport/`, Compose and the ViewModels in `features/gradeexport/`, DI in `feature/export/di/`.
- `EvaluationTable` and `ClassTable` are pure: grades in, `SheetTable` out. The preview, the file and the copy use the same table.
- `GradeTablePreview` keeps the first column in sight while the others scroll sideways: its cells are placed at the scroll position. Only that column wraps, and it is narrowed where the view is small (`GradeTablePreviewTest`).
- Columns: a criterion says its main criterion only when two have the same name; evaluations with the same name are numbered. A class table matches students by id, so namesakes stay apart. Who left comes last, unmarked.
- `TableDelivery` saves or copies and starts the snackbar; the window then closes through the one-shot event `Close`. A cancelled dialog changes nothing, an error stays in the window until the next try.
- It never claims more than the saver knows (`SavedPlace`): a browser is "downloading" (a long snackbar, as it says what to do when nothing arrives), after the iOS share sheet nothing is said.
- While a system dialog is open (`isBusy`) further taps do nothing, so there is one file.
- `ClassExportUIModel`: everything is ticked; unticked ids are kept, so an evaluation that is added meanwhile is ticked. "Continue" reads the grades of the ticked ones; "Back" drops a read which still runs. A class that is deleted meanwhile closes the window.
- A copy has the decimal separator of the device, read at the press; a saved file needs none, as a workbook has numbers. The column titles are strings (`tableTexts()`), as they are translated, and come with the command.
- Cells (`GradeCells.kt`): names and titles are `TableCell.Text`, final grades and criterion levels `TableCell.Grade`, percentages `TableCell.Number`, a missing value an empty text. A percentage has the decimals the teacher chose (#398), written with the scale of its own evaluation (`EvaluationGrades.gradeScale`). The rounding of "Export results" is in its UI state, because its preview is live; "Export grades" reads it when it saves or copies.
- Pupil data: never log a file name, path, exception or content. The `toString` of the UI states hides it.
- The ViewModels are `dialogScopedViewModel`, so closing the window ends an export. State is not saved: after the process ended the window is fresh.

## Depends on / used by
- Depends on `:feature:export:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`. Used by `:composeApp`.

## Verify
`src/commonTest` (tables, UI models with `ExportTestRun`) and `src/jvmTest` (windows).
```bash
./gradlew :feature:export:impl:jvmTest :feature:export:impl:testAndroidHostTest :composeApp:jvmTest  # ExportInAppTest goes from each button to the file
./gradlew :feature:export:impl:ktlintCheck :feature:export:impl:compileKotlinWasmJs  # ktlintCheck exits 0 with violations: read the output
```
