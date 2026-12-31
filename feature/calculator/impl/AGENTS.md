# :feature:calculator:impl — grade calculator screen

## Purpose
Converts between points, percentage and grade for one selected grade scale, in any direction.

## Public surface
- `calculatorFeatureModule` (Koin): the only public symbol; binds `CalculatorScreenEntry`. Everything else is `internal`.

## How it works
- Flow: `GradeScaleCalculatorScreen` → `CalculatorViewModel` → `CalculatorUIModel.sendCommand(CalculatorUIEvent)` (the commands are named `UIEvent`) → `GradeScaleCalculatorUIState`. UIModel and state are in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/features/calculator/`.
- The only inputs kept are scale id, total points (default 10, not taken from the scale) and percentage 0..1 (default 1). `SetPoints` stores `points / total`, `SetGradeName` stores the percentage that the strategy of `GetChosenGradeStrategyUseCase` gives (threshold, middle or highest percentage, #397), so changing the total keeps the percentage and rescales points.
- The strategy is a plain `var`, not Compose state: a changed setting reaches the open screen at once but changes nothing on it until a grade is chosen again.
- All derived values (grade, formatted strings, +/-0.5 and +/-1 steps) are stored `val`s of the state. The texts of percentage and points come from `rounding`, the `ResultRounding` of `GetResultRoundingUseCase` (#398): the teacher's decimals, but never a number that would earn another grade. Unlike the strategy it is observed, so the open screen follows the setting at once. Total points stay as typed. Invalid or out-of-range commands are ignored.
- The scale id is read once from `GetLastSelectedGradeScaleIdUseCase` at start and written on selection; the grade scale list and weighted calculator share that preference but changes are not observed live.
- Percentage and points go through `numberFieldManager`, which gets the exact number beside the text, total points through `textFieldManager`; all three through `apply*Input` from `:core:ui`. A left field shows the rounded text ("57") and the exact number stays (56.67). A cleared field stays blank while focused and the last value returns on blur.
- In the parameters card two fields share a row only while each gets 120 dp × font scale (`CalculatorFieldPair`); decide this from the width alone, or fields move while the teacher types. The grade dropdown has smaller text and passes `keepStandardHeight`, so it is as high as the percentage field beside it (#385, `CalculatorFieldRowHeightTest`).
- Large text and narrow cards (#289; two cards side by side on a 10" tablet upright are 294 dp each): `GradeHeadline` puts percentage and points below the grade badge where they would break beside it, and `QuickAdjustSteppers` wraps in pairs (minus, plus), never one button alone.
- `CalculatorContent` puts result and parameter cards side by side from 560 dp; `AdaptiveGradeScaleSelector` shows a scale list pane on wide windows, else a dropdown is used. The screen's `modifier` goes to the selector, not to a pane: it carries the insets, which the list pane needs too.
- `CalculatorHeader` has the "?" and, with an `onOpenSettings`, the gear (#396). The gear stays without a selected scale. A wide window can need it too: a half-folded tablet has the list pane, but no navigation rail. On phones both stand in `GradeScaleSelectorRow` of `:core:ui`, which puts them below the dropdown before they cut its label. That label is larger until a scale is chosen, so the first choice may move them up beside it.
- Help marks (#351): the total points field, the inputs (points, percentage and grade dropdown share one mark) and the quick adjust steppers are marked. The "?" is in `CalculatorHeader`, only with a selected scale: without one these elements are not there.

## Depends on / used by
- Depends on: `:feature:calculator:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`.
- Used by: `:composeApp` only (`/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/di/MainModule.kt` includes the Koin module). No other feature depends on it.

## Verify
Tests in `src/commonTest/kotlin/de/felixlf/gradingscale2/`: state and UIModel under `entities/features/calculator/`, field editing regressions under `features/calculator/`. Compose layout tests and `CalculatorContentFieldsTest` (the fields with whole numbers) are in `src/jvmTest`. `composeApp` also has `CalculatorTabTest`.
```bash
./gradlew :feature:calculator:impl:jvmTest :feature:calculator:impl:testAndroidHostTest
./gradlew :feature:calculator:impl:ktlintCheck :composeApp:compileKotlinJvm  # ktlintCheck exits 0 with violations: read the output
```

## Gotchas and open work
- Still Molecule (`MoleculeUIModel`): state is Compose `mutableStateOf`; tests use the local `TestStateProducer`.
- `SelectGradeScale` takes a name, not an id. This relies on unique scale names: the add and rename dialog rejects duplicates and import renames them.
