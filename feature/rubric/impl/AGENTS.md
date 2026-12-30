# :feature:rubric:impl — rubric wizard and editor, evaluations, grading

## Purpose
All rubric screens and presentation logic: list, 5-step wizard, auto-saving editor, evaluations (list, new, students) and grading.

## Public surface
- `rubricFeatureModule` (`src/commonMain/kotlin/de/felixlf/gradingscale2/feature/rubric/di/RubricFeatureModule.kt`), includes `evaluationFeatureModule`; binds every `*ScreenEntry` of `:feature:rubric:api`. Everything else is `internal`.

## Map
UI is in `src/commonMain/kotlin/de/felixlf/gradingscale2/features/rubric/`, logic (UIModel, UIState, Command, pure rules) in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/features/rubric/`. Names below are folders in one or both.
- **list**: rubric list, drafts apart, the card to shared rubrics (`FindSharedCard`, only when the app passes `onFindShared`), and under an imported rubric where it came from (`GetImportedItemsUseCase`, empty without a sharing server). **wizard**: create flow, `CreateRubricSessionReducer`, saved state. **editor**: edit flow, auto-save, lock and evaluation rules.
- **weights**: donut weights modal, used by wizard and editor. If the tree changes below the open modal, weights set there stay when the criteria are the same (`WeightsEditorReducer.moveTo`), else it starts again; a new in-use warning alone changes only the warning. **evaluations**: all-evaluations list (its body goes through `LocalListNotice`, the cards of a new device), filter, "New evaluation" windows. **students**: one evaluation, rename, delete, export (`canExport`: only with students and known results).
- **grading** (UI subfolder "desktop"): phone screen and desktop grid on one `GradeStudentUIModel`.
- **components** (UI only): criteria tree with drag, split, delete, undo; route back/Esc helpers. Subfolders: levels, descriptors, share (grade pie).

## How it works
- UIModels are pure Kotlin (`combine` + `stateIn`, no Molecule) with an injected `uiModelScope` (immediate dispatcher); ViewModels delegate to them. `sendCommand` reads shared `stateIn` flows, not the lagging `uiState`.
- Editor: the working copy is seeded once (`Load`) and never replaced by database emissions, which would revert newer typing; only `OtherDeviceIntake` merges into it (below). `RubricAutoSaver` debounces 500 ms, serializes writes and finishes a started one (`NonCancellable`); Back, Duplicate and "Use for evaluation" flush first. After a failed Back flush the next Back closes.
- Editor: the share button (only with a `shareWindow` from the app) sends `Share`, which flushes like "Use for evaluation" and opens the window on `OpenShare`, so the window reads what is on screen. A failed flush opens nothing; a draft stays a draft.
- Editor: a change stored elsewhere while it is open survives the next save (#114). `EditedRubricWriter` passes each save its `base`: the rubric as opened, then the editor's last written copy, never the merged result; after an intake it is what was stored then.
- Editor, change from another device (#122): `OtherDeviceIntake` subscribes to `EditorSync.changesOf` before the first read of the rubric and looks at storage on each report and each time the editor is shown (`Shown`). Between two writes and without a suspension it changes working copy, waiting copy of the saver and `base` together; changing one alone would undo the other device's change. Typing wins over the same part (the criteria tree is one part): while it is unsaved, and until 5 s after its last change (`RecentTyping`, #372), because the auto-save stores each pause and sync sends it, so for storage it is no change of this device any more. A typed part that already lost its place in storage is submitted again; nothing else is, or two open editors would write for ever. Two who type in the same part at once (one field, or anywhere in the criteria tree) overwrite each other in storage until 5 s after their last letter, then both show the last one saved. Only `EditRubricCommand.Typing` counts; a chosen scale does not. Every other change of the draft goes through `draftChanged(isTyping = false)`, or taken-over parts would look typed. The first sign-in reports no change, so an editor that stays visible shows what it wrote only when it is shown again.
- The note about it (`OtherDeviceNote`, `OtherDeviceNoteSnackbar`) comes only if the editor's own comparison finds a changed part, names the parts and highlights no field (decided by the owner, 2026-12-29). It waits behind other messages, joins an unread note, is offered again after a tab change, and its OK also confirms the `RubricCombined` entries that came with it. Every look notes which entries exist, also one without a note, so OK confirms none from an earlier look.
- Release switch: `provideEditorSync` asks `AccountFeatures` first. Off it gives `EditorSyncOff`: nobody listens, nothing of sync is created, and the editor does not look at storage again.
- Editor: `EditedRubricWriter` stashes grades a save removed and restores them when the criterion is a leaf again (tree Undo). `ScaleLockRule`: an in-use one-per-grade rubric cannot change its scale.
- Scale lookup goes through `EditorScaleResolver` / `GradeScaleResolver`: a shipped scale that a version before #97 re-created (same id, new grade ids) is not the old one. A deleted scale's levels are kept in `deletedScaleLevels`.
- "Restore the scale" (#328, `ScaleDeletedMessage` in the editor, not in the wizard) shows while `CanRestoreDeletedScaleUseCase` says yes. It saves the rubric first; the restored scale arrives through the scales flow and unlocks the open editor.
- Wizard: nothing is stored until "Save" or "Save as draft". `WizardSnapshot` goes into `SavedStateHandle` (size-capped by `WizardSnapshotCodec`). `MaterialiseLevelSuggestion` in the screen supplies localized level names.
- A damaged grade (`CriterionGrade.isDamaged`) shows "Can't be read. Choose again." on the phone card and the desktop header, with a clear action in the level sheet and the header; result texts and student status lines name it in the error colour, and the evaluation counts as started.
- A grade whose level is gone (`LeafCriterionResult.isLevelGone`) shows "This level no longer exists. Choose again." with "?" like a damaged one, can be cleared, and gets a footnote that names the level when a stored scale or `deletedScaleLevels` knows the grade id (never a custom level id). Only sync takes a level from a used rubric; a released build can get there without it only with test data from before #97 (a shipped scale created again with new grade ids). All of this is behind `AccountFeatures`, at one point of `GradeStudentUIStateBuilder` (`withoutGoneLevels`): off, the grading state is that of a missing grade, and no scale is read. The student status is not gated: "0 of 7 graded", not "Not started".
- Grading: each choice is written at once by `GradeWriter` (serialized, `NonCancellable`); `PendingGrades` bridges until the results flow shows it, so "saved", counts and auto-advance agree.
- Sync word (#121): editor and grading add `GetSyncWordUseCase` to the save state ("Synced", "Saved on this device"; desktop grading: an amber pill with the waiting count). "Saving…" and "Not saved" always win (`shownSyncWord`); screen readers keep hearing "Saved", because uploads change the word during typing. The word never delays the screen (`onStart`); without sync it is `Unsaid`. The compact result bar of small phones shows none.
- Help marks (#352) are only on the two lists; the "?" stands in their `ListTopBar` once they are loaded. Marked are the "New rubric" button of `RubricListContent`, and in the evaluations the "New evaluation" button or, without evaluation and usable rubric, the button of `EvaluationListEmptyState`: one target, never both at once. The parts beside them are marked in `composeApp`.
- A class is shown as "Class 9b" (`classText`); a name that already holds the word ("Class 8B") stands alone.
- `UIEvent`s are buffered channels; navigation goes through entry callbacks, taps guarded by resumed state. Snackbars use `ShowSnackbarUseCase` and start before the navigating event.
- Screens can be hidden by a tab change without disposal of their ViewModel: the editor saves on hide (`OnRouteHidden`), `PendingUndos` offers Undo and the unread note again, list filter and graded student are saved on each change.

## Depends on / used by
- `:feature:rubric:api`, `:core:domain` (`RubricDraft`, `RubricCalculator`, `WeightMath`), `:core:usecases:api`, `:core:presentation`, `:core:ui` (strings, `AdaptiveLayout`, snackbar use case).
- Used only by `:composeApp`; its navigation tests under `/composeApp/src/jvmTest/kotlin/de/felixlf/gradingscale2/navigation/` exercise these screens.

## Verify
- `./gradlew :feature:rubric:impl:jvmTest` (`commonTest` + Compose UI tests in `src/jvmTest`); `:feature:rubric:impl:testAndroidHostTest` (`commonTest`).
- After DI, route or entry changes: `./gradlew :composeApp:jvmTest :composeApp:compileKotlinWasmJs`. Lint: `:feature:rubric:impl:ktlintCheck` (exits 0 even with violations).
- Renders are opt-in: without `PREVIEW_OUTPUT_DIR` the `*PreviewRenderTest`s write nothing (`/tools/preview-renderer`).

## Gotchas and open work
- Known limit (#372): if the pull itself merges (another part is unsent) and takes the other device's name, the entry in "What sync changed" says so although the editor then stores the typed name again.
- Three package roots: `...feature.rubric.di`, `...features.rubric` (UI), `...entities.features.rubric` (logic).
- Known limit (#122): a keystroke in a criterion name between an intake and the next recomposition sends the old tree, which then wins, as if typed a moment earlier.
- `CriteriaTreeLayout` is a transitional typealias of `AdaptiveLayout`: use `AdaptiveLayout` in new code; rename and removal are pending.
- In the editor only "Use for evaluation" publishes a draft, also if the form is then cancelled; editing, Back and Duplicate keep `isDraft`. The button is on for drafts because `EvaluationBlockerRule.of` ignores `isDraft` (`isUsable` excludes drafts).
- `WeightsEditorUIModel` has no ViewModel (`factory`, scope cancelled in `WeightsEditorModal`): its draft is lost if the composition is recreated. Android handles rotation itself (`configChanges`).
- UIModels still use `StringResource` for snackbars (harness `UiText` target not introduced).
- Issue numbers in KDoc: #15 weights, #18 wizard, #20 editor, #21 evaluations, #22/#23 grading phone/desktop, #68 navigation, #76/#77 descriptors on scale change.
