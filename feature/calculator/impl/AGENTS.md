# :feature:calculator:impl — grade calculator screen

## Purpose
Converts between points, percentage and grade for one selected grade scale, in any direction.

## Public surface
- `calculatorFeatureModule` (Koin): the only public symbol; binds `CalculatorScreenEntry`. Everything else is `internal`.

## How it works
- Flow: `GradeScaleCalculatorScreen` → `CalculatorViewModel` → `CalculatorUIModel.sendCommand(CalculatorUIEvent)` (the commands are named `UIEvent`) → `GradeScaleCalculatorUIState`. UIModel and state are in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/features/calculator/`.
- The only inputs kept are scale id, total points (default 10, not taken from the scale) and percentage 0..1 (default 1). `SetPoints` stores `points / total`, `SetGradeName` stores that grade's threshold, so changing the total keeps the percentage and rescales points.
- All derived values (grade, formatted strings, +/-0.5 and +/-1 steps) are stored `val`s of the state. Invalid or out-of-range commands are ignored.
- The scale id is read once from `GetLastSelectedGradeScaleIdUseCase` at start and written on selection; the grade scale list and weighted calculator share that preference but changes are not observed live.
- Text fields go through `textFieldManager` and `apply*Input` from `:core:ui`: a cleared field stays blank while focused and the last value returns on blur.
- `CalculatorContent` puts result and parameter cards side by side from 560 dp; `AdaptiveGradeScaleSelector` shows a scale list pane on wide windows, else a dropdown is used.

## Depends on / used by
- Depends on: `:feature:calculator:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`.
- Used by: `:composeApp` only (`/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/di/MainModule.kt` includes the Koin module). No other feature depends on it.

## Verify
Tests in `src/commonTest/kotlin/de/felixlf/gradingscale2/`: state and UIModel under `entities/features/calculator/`, field editing regressions under `features/calculator/`. `composeApp` also has `CalculatorTabTest`.
```bash
./gradlew :feature:calculator:impl:jvmTest :feature:calculator:impl:testAndroidHostTest
./gradlew :feature:calculator:impl:ktlintCheck :composeApp:compileKotlinJvm  # ktlintCheck exits 0 with violations: read the output
```

## Gotchas and open work
- Still Molecule (`MoleculeUIModel`): state is Compose `mutableStateOf`; tests use the local `TestStateProducer`.
- `SelectGradeScale` takes a name, not an id. This relies on unique scale names: the add and rename dialog rejects duplicates and import renames them.
- #146: the grade is looked up without the `1e-9` epsilon, so 8.1 of 10 points misses an 81 % threshold.
- #148: `percentageString` is rounded to 2 decimals, not cut: 80.999 % reads "81 %" with the grade below 81 %.
