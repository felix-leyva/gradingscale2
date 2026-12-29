# :feature:rubric:impl — rubric wizard and editor, evaluations, grading

## Purpose
All rubric screens and presentation logic: list, 5-step wizard, auto-saving editor, evaluations (list, new, students) and grading.

## Public surface
- `rubricFeatureModule` (`src/commonMain/kotlin/de/felixlf/gradingscale2/feature/rubric/di/RubricFeatureModule.kt`), includes `evaluationFeatureModule`; binds every `*ScreenEntry` of `:feature:rubric:api`. Everything else is `internal`.

## Map
UI is in `src/commonMain/kotlin/de/felixlf/gradingscale2/features/rubric/`, logic (UIModel, UIState, Command, pure rules) in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/features/rubric/`. Names below are folders in one or both.
- **list**: rubric list, drafts apart, the card to shared rubrics (`FindSharedCard`, only when the app passes `onFindShared`), and under an imported rubric where it came from (`GetImportedItemsUseCase`, empty without a sharing server). **wizard**: create flow, `CreateRubricSessionReducer`, saved state. **editor**: edit flow, auto-save, lock and evaluation rules.
- **weights**: donut weights modal, used by wizard and editor. **evaluations**: all-evaluations list (its body goes through `LocalListNotice`, the cards of a new device), filter, "New evaluation" windows. **students**: one evaluation, rename, delete, export (`canExport`: only with students and known results).
- **grading** (UI subfolder "desktop"): phone screen and desktop grid on one `GradeStudentUIModel`.
- **components** (UI only): criteria tree with drag, split, delete, undo; route back/Esc helpers. Subfolders: levels, descriptors, share (grade pie).

## How it works
- UIModels are pure Kotlin (`combine` + `stateIn`, no Molecule) with an injected `uiModelScope` (immediate dispatcher); ViewModels delegate to them. `sendCommand` reads shared `stateIn` flows, not the lagging `uiState`.
- Editor: the working copy is seeded once (`Load`) and never replaced by database emissions, which would revert newer typing. `RubricAutoSaver` debounces 500 ms, serializes writes and finishes a started one (`NonCancellable`); Back, Duplicate and "Use for evaluation" flush first. After a failed Back flush the next Back closes.
- Editor: the share button (only with a `shareWindow` from the app) sends `Share`, which flushes like "Use for evaluation" and opens the window on `OpenShare`, so the window reads what is on screen. A failed flush opens nothing; a draft stays a draft.
- Editor: a change stored elsewhere while it is open (sync, a deleted scale) survives the next save but is not shown until the rubric is opened again (#114). `EditedRubricWriter` passes each save its `base`: the rubric as opened, then the editor's last written copy, never the merged result.
- Editor: `EditedRubricWriter` stashes grades a save removed and restores them when the criterion is a leaf again (tree Undo). `ScaleLockRule`: an in-use one-per-grade rubric cannot change its scale.
- Scale lookup goes through `EditorScaleResolver` / `GradeScaleResolver`: a shipped scale that a version before #97 re-created (same id, new grade ids) is not the old one. A deleted scale's levels are kept in `deletedScaleLevels`.
- "Restore the scale" (#328, `ScaleDeletedMessage` in the editor, not in the wizard) shows while `CanRestoreDeletedScaleUseCase` says yes. It saves the rubric first; the restored scale arrives through the scales flow and unlocks the open editor.
- Wizard: nothing is stored until "Save" or "Save as draft". `WizardSnapshot` goes into `SavedStateHandle` (size-capped by `WizardSnapshotCodec`). `MaterialiseLevelSuggestion` in the screen supplies localized level names.
- A damaged grade (`CriterionGrade.isDamaged`) shows "Can't be read. Choose again." on the phone card and the desktop header, with a clear action in the level sheet and the header; result texts and student status lines name it in the error colour, and the evaluation counts as started.
- A grade whose level is gone (`LeafCriterionResult.isLevelGone`) shows "This level no longer exists. Choose again." with "?" like a damaged one, can be cleared, and gets a footnote that names the level when a stored scale or `deletedScaleLevels` knows the grade id (never a custom level id). Only sync takes a level from a used rubric; a released build can get there without it only with test data from before #97 (a shipped scale created again with new grade ids). All of this is behind `AccountFeatures`, at one point of `GradeStudentUIStateBuilder` (`withoutGoneLevels`): off, the grading state is that of a missing grade, and no scale is read. The student status is not gated: "0 of 7 graded", not "Not started".
- Grading: each choice is written at once by `GradeWriter` (serialized, `NonCancellable`); `PendingGrades` bridges until the results flow shows it, so "saved", counts and auto-advance agree.
- Sync word (#121): editor and grading add `GetSyncWordUseCase` to the save state ("Synced", "Saved on this device"; desktop grading: an amber pill with the waiting count). "Saving…" and "Not saved" always win (`shownSyncWord`); screen readers keep hearing "Saved", because uploads change the word during typing. The word never delays the screen (`onStart`); without sync it is `Unsaid`. The compact result bar of small phones shows none.
- A class is shown as "Class 9b" (`classText`); a name that already holds the word ("Class 8B") stands alone.
- `UIEvent`s are buffered channels; navigation goes through entry callbacks, taps guarded by resumed state. Snackbars use `ShowSnackbarUseCase` and start before the navigating event.
- Screens can be hidden by a tab change without disposal of their ViewModel: the editor saves on hide (`OnRouteHidden`), `PendingUndos` offers Undo again, list filter and graded student are saved on each change.

## Depends on / used by
- `:feature:rubric:api`, `:core:domain` (`RubricDraft`, `RubricCalculator`, `WeightMath`), `:core:usecases:api`, `:core:presentation`, `:core:ui` (strings, `AdaptiveLayout`, snackbar use case).
- Used only by `:composeApp`; its navigation tests under `/composeApp/src/jvmTest/kotlin/de/felixlf/gradingscale2/navigation/` exercise these screens.

## Verify
- `./gradlew :feature:rubric:impl:jvmTest` (`commonTest` + Compose UI tests in `src/jvmTest`); `:feature:rubric:impl:testAndroidHostTest` (`commonTest`).
- After DI, route or entry changes: `./gradlew :composeApp:jvmTest :composeApp:compileKotlinWasmJs`. Lint: `:feature:rubric:impl:ktlintCheck` (exits 0 even with violations).
- Renders are opt-in: without `PREVIEW_OUTPUT_DIR` the `*PreviewRenderTest`s write nothing (`/tools/preview-renderer`).

## Gotchas and open work
- Three package roots: `...feature.rubric.di`, `...features.rubric` (UI), `...entities.features.rubric` (logic).
- `CriteriaTreeLayout` is a transitional typealias of `AdaptiveLayout`: use `AdaptiveLayout` in new code; rename and removal are pending.
- In the editor only "Use for evaluation" publishes a draft, also if the form is then cancelled; editing, Back and Duplicate keep `isDraft`. The button is on for drafts because `EvaluationBlockerRule.of` ignores `isDraft` (`isUsable` excludes drafts).
- `WeightsEditorUIModel` has no ViewModel (`factory`, scope cancelled in `WeightsEditorModal`): its draft is lost if the composition is recreated. Android handles rotation itself (`configChanges`).
- UIModels still use `StringResource` for snackbars (harness `UiText` target not introduced).
- Issue numbers in KDoc: #15 weights, #18 wizard, #20 editor, #21 evaluations, #22/#23 grading phone/desktop, #68 navigation, #76/#77 descriptors on scale change.
