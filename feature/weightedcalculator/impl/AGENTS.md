# :feature:weightedcalculator:impl — weighted average of partial grades

## Purpose
Keeps a list of partial results (percentage and weight) and shows their weighted average as a grade of the selected scale.

## Public surface
- `weightedCalculatorFeatureModule` (Koin): the only public symbol; binds `WeightedCalculatorScreenEntry`. Everything else is `internal`.

## How it works
- Screen: `WeightedGradeCalculatorScreen` → `WeightedCalculatorViewModelWithEvents` → `WeightCalculatorUIModelWithEvents` (`WeightedCalculatorCommand` → `WeightCalculatorUIState`), in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/features/weightedgradecalculator/`.
- Edit dialog: `GradeEditDialog` with its own `WeightedGradeDialogUIModelWithEvents` (`dialog/` subfolder), scoped by `dialogScopedViewModel`. It edits percentage, points (`percentage * weight`) and total (`weight`); points above the total raise the total. The fields are in the stateless `WeightedGradeFields`.
- `SelectGradeName` sets the percentage that the strategy of `GetChosenGradeStrategyUseCase` gives (threshold, middle or highest percentage, #397). The strategy is a plain `var`, not Compose state: a changed setting reaches the open dialog at once but changes nothing on it until a grade is chosen again. `Init` never uses it: stored grades keep their percentage.
- "100%" / "0%" in the dialog (#371) only set, a second tap does nothing: a partial grade always has a percentage. They also write the texts of the percentage and points fields (the written points are not sent back), because `textFieldManager` leaves a field alone when the state does not change (cleared at 100%) or changes by an echo's width.
- The line under the grade says what it covers (`gradeRange`, from `GradeScale.percentRangeAt`), for a typed percentage too.
- A new grade is a draft in `WeightedGradeDialogCoordinator` (in the screen file), stored only on Save; an existing one is opened via `SelectGrade(id)`.
- Stored grades have only id, percentage, weight: one global list, not per scale. Changing the scale renames every grade and the result. Percent texts beside a grade are cut (as `gradedPercentText()`), never rounded.
- Writes go through `UpsertWeightedGradeUseCase` / `DeleteWeightedGradeUseCase` and the list comes back as a flow. Delete has no confirmation or Undo.
- `isLoading` means the scale list has not arrived. A loaded empty list (`hasNoGradeScales`) shows `NoGradeScalesPlaceholder`; the stored grades are kept and return with the next scale.
- With an `onOpenSettings` the gear (#396) stands beside the "?" in both tops, and above the text of `NoGradeScalesPlaceholder`, where there is no "?". On phones `GradeScaleSelectorRow` of `:core:ui` lays them out; its `selectorModifier` has the help mark, so that the mark frames the dropdown alone.
- Help marks (#352): marked are the scale dropdown or, on wide windows, the list pane; the button that adds a grade (the placeholder's while there are none, else the floating "+" or the one in the wide title row, never two); and `WeightedHeroSummaryCard`. The "?" stands beside the dropdown (`WeightedPhoneTop`) or in the title row (`WeightedWideTop`). They show without a chosen scale too, but not while scales load or none exist.
- All that stands above the partial grades is **one** item of the lazy list or grid: as items of their own the marked elements would be gone when scrolled away, and a mark could not scroll back to them.
- The selected scale id is read once and written on selection, sharing the preference of the calculator and grade scale list.

## Depends on / used by
- Depends on: `:feature:weightedcalculator:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`.
- Used by: `:composeApp` only (`/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/di/MainModule.kt` includes the Koin module). No other feature depends on it.

## Verify
Tests in `src/commonTest/kotlin/de/felixlf/gradingscale2/`: UIModels and states under `entities/features/weightedgradecalculator/`, draft coordinator and save rules under `features/weightedgradecalculator/`. Compose UI tests in `src/jvmTest`.
```bash
./gradlew :feature:weightedcalculator:impl:jvmTest :feature:weightedcalculator:impl:testAndroidHostTest
./gradlew :feature:weightedcalculator:impl:ktlintCheck :composeApp:compileKotlinJvm  # ktlintCheck exits 0 with violations: read the output
```

## Gotchas and open work
- Still Molecule for both UIModels; the event channels and event types are unused.
- `AddGradeAtPos.position` is ignored: a new entry goes to the end, an edited one keeps its place.
- `WeightCalculatorUIState` is a plain class (no equality). Package is `weightedgradecalculator`, module `weightedcalculator`.
