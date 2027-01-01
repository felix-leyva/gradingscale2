# :feature:gradescales:impl — grade scale list, editor and table export

## Purpose
Shows the grades of one scale with the points needed, and lets the user create, rename and delete scales, add and edit grades and copy or save a table for an exam.

## Public surface
- `gradeScalesFeatureModule` (Koin): the only public symbol; binds `GradeScalesScreenEntry`. Everything else is `internal`.

## How it works
Each part is a UIModel in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/features/` plus a ViewModel and composable in `src/commonMain/kotlin/de/felixlf/gradingscale2/features/list/`:
- List: `GradeListUIModel` (`GradeScaleListUIEvent` → `GradeScaleListUIState`). `GradeScaleListScreen` holds the open dialog itself as `GradeScaleListDialogCommand`. With no scale at all (`hasNoGradeScales`: loaded and empty, since deleted shipped scales stay deleted) it shows `NoGradeScalesContent`, whose button opens the same dialog.
- Grade dialog: `UpsertGradeUIFactory`; input is 0..100, stored 0..1. Save updates, "Save as new" inserts; duplicate names and percentages are refused. An untouched percentage field keeps the stored fraction (`PercentageInput.kt`); each error has a sentence (`UpsertGradeErrorMessage.kt`). A failed save keeps the dialog open with its input and shows a sentence in the same place (`saveFailed`, not an `Error`, so the buttons stay enabled); changing a field clears it. It opens in `AdaptiveModal` (sheet on phones, so fields and buttons stay reachable above the keyboard), as the export does; the other dialogs here are still plain `Dialog`s.
- Scale dialog: `UpsertGradeScaleUIStateFactory`; names must be non-blank and unique. A new scale starts with one grade at 50 %. A failed save returns to the loaded dialog with the name and shows a sentence under the field (`saveFailed`, not an `Error`, so Save stays enabled); only a changed name or a new save clears it.
- Points needed, in the list and in the table, are texts of `ResultRounding.neededPointsText` (#398): the teacher's decimals, never fewer points than the grade starts at. Both UIModels observe `GetResultRoundingUseCase`, so an open screen follows the setting at once. Percentages are thresholds and total points stay as typed: neither follows it.
- Export: `ExportExamTableUIModel` builds rows with `ExamTableDataBuilder` in the composition only; saving and copying take rows, options and headers from one read of `uiState.value`, so they are what the preview shows. It formats HTML/TSV and writes through `TableClipboardExporter`; `ExamTableSaver` writes the same table (`ExamTableSheet`) as an `.xlsx` file with `WorkbookWriter` and saves it through `ExportFileSaver` (both ports implemented per platform in `composeApp`). `ExamTableTexts` writes the cells of the preview and the file, thresholds from `TableCell.Number` so that both agree; a range is a text in the file, the one place of the file with the device's decimal separator. The HTML and TSV formatters take the points from the same row (`ExamTableRow` holds them as texts), write the percentages themselves and get the separator with each call (the copy events carry it). A failed save stays in the dialog until the next try, a cancelled one says nothing. The hint about a browser download is a long snackbar.
- Dialog ViewModels come from `dialogScopedViewModel`, so their state dies with the dialog.
- Header: its floating labels need room above the fields (the card clips). On phones the dropdown is `GradeScaleSelectorRow` of `:core:ui`: the view toggle and the menu go below it where its label does not fit beside them (#419). The total points label stays on one line; the wide total points field grows with the label's font, and the wide header wraps its buttons below the field when they do not fit, as at 840 dp or with large text (`GradeScaleListHeaderLabelsTest`).
- Help marks (#351): marked are the scale dropdown or, on wide windows, the list pane (`listPaneModifier` of `AdaptiveGradeScaleSelector`; both only once there are scales), and the total points field in both headers. The "?" stands after the view toggle in the wide header, and after the total points field on phones (beside the dropdown it cut the dropdown's label). The third mark, the navigation, belongs to `:composeApp`.
- Total points typed in the header only changes this view (default 10); it is not saved. The selected scale id is persisted and read once at start.
- A scale imported from a share says so under the header (`importedFromText`). `scaleToShow` of the entry is sent as `SelectGradeScaleById`, so it is persisted like a choice from the list.
- With a `shareWindow` the scale menu (and the wide row) offers "Share a copy…" (`GradeScaleListDialogCommand.Share`); without one there is no trace of it.
- With an `onOpenSettings` "Settings" (#396) is the last item of the scale menu and of the wide row. It is a plain callback and no `GradeScaleListDialogCommand`, as the window belongs to the app. While scales exist but none is chosen, as on a new device, `GradeScaleListHeader` shows the gear (`SettingsButton`) beside the "?": this is the start screen. Not beside the dropdown, whose label is larger while nothing is chosen and needs the room on phones. With no scale at all there is no header and so no way to the settings here; the other tabs have one.
- Deleting a scale uses `DeleteGradeScaleUseCase`, which first copies the levels into rubrics that need them, then the next scale is selected. A failed delete shows a snackbar and changes nothing. The question before it (`DeleteGradeScaleUIModel`, `DeleteGradeScaleMessage`) names the graded rubrics that show no results without the scale; the button waits for the names, and after 5 s the dialog says that it cannot tell.

## Depends on / used by
- Depends on: `:feature:gradescales:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`.
- Used by: `:composeApp` only (`/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/di/MainModule.kt` includes the Koin module). No other feature depends on it.

## Verify
Compose UI and render tests in `src/jvmTest`. Other tests in `src/commonTest/kotlin/de/felixlf/gradingscale2/`: `entities/features/list/`, `entities/features/export/`, and `features/` (`EditGradeViewModelTest` tests `UpsertGradeUIFactory`). `GradeListUIModelKoinInjectionTest` guards the delete injection.
```bash
./gradlew :feature:gradescales:impl:jvmTest :feature:gradescales:impl:testAndroidHostTest
./gradlew :feature:gradescales:impl:ktlintCheck :composeApp:compileKotlinJvm  # ktlintCheck exits 0 with violations: read the output
```

## Gotchas and open work
- All four UIModels are Molecule. There is no way to delete a single grade (a missing feature): `UpsertGradeUIEvent.Delete` is a `TODO()` that nothing sends.
- `GradeListUIModel` has a defaulted nullable `deleteGradeScaleUseCase` (against the harness Koin rule); without it delete does nothing.
- Export closes through a resettable flag `isDelivered` in the UIState (harness wants a UIEvent).
