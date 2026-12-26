# :feature:weightedcalculator:impl — weighted average of partial grades

## Purpose
Keeps a list of partial results (percentage and weight) and shows their weighted average as a grade of the selected scale.

## Public surface
- `weightedCalculatorFeatureModule` (Koin): the only public symbol; binds `WeightedCalculatorScreenEntry`. Everything else is `internal`.

## How it works
- Screen: `WeightedGradeCalculatorScreen` → `WeightedCalculatorViewModelWithEvents` → `WeightCalculatorUIModelWithEvents` (`WeightedCalculatorCommand` → `WeightCalculatorUIState`), in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/features/weightedgradecalculator/`.
- Edit dialog: `GradeEditDialog` with its own `WeightedGradeDialogUIModelWithEvents` (`dialog/` subfolder), scoped by `dialogScopedViewModel`. It edits percentage, points (`percentage * weight`) and total (`weight`); points above the total raise the total.
- A new grade is a draft in `WeightedGradeDialogCoordinator` (in the screen file), stored only on Save; an existing one is opened via `SelectGrade(id)`.
- Stored grades have only id, percentage, weight: one global list, not per scale. Changing the scale renames every grade and the result.
- Writes go through `UpsertWeightedGradeUseCase` / `DeleteWeightedGradeUseCase` and the list comes back as a flow. Delete has no confirmation or Undo.
- The selected scale id is read once and written on selection, sharing the preference of the calculator and grade scale list.

## Depends on / used by
- Depends on: `:feature:weightedcalculator:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`.
- Used by: `:composeApp` only (`/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/di/MainModule.kt` includes the Koin module). No other feature depends on it.

## Verify
Tests in `src/commonTest/kotlin/de/felixlf/gradingscale2/`: UIModels and states under `entities/features/weightedgradecalculator/`, draft coordinator and save rules under `features/weightedgradecalculator/`.
```bash
./gradlew :feature:weightedcalculator:impl:jvmTest :feature:weightedcalculator:impl:testAndroidHostTest
./gradlew :feature:weightedcalculator:impl:ktlintCheck :composeApp:compileKotlinJvm  # ktlintCheck exits 0 with violations: read the output
```

## Gotchas and open work
- Still Molecule for both UIModels; the event channels and event types are unused.
- #146: the average and each entry are looked up without the `1e-9` epsilon, so a value exactly on a threshold can get the grade below (three entries of 70 % with the default weight 1).
- `isLoading` only means the scale list is empty. `GetAllGradeScalesUseCase` seeds the shipped scales when subscribed with none stored, so it lasts only if seeding fails.
- #149: with SQLDelight an edited entry moves to the end (`INSERT OR REPLACE`, no `ORDER BY`); web keeps the order. `AddGradeAtPos.position` is ignored.
- `WeightCalculatorUIState` is a plain class (no equality). Package is `weightedgradecalculator`, module `weightedcalculator`.
