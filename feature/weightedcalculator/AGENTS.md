# feature/weightedcalculator — weighted average

## Map
- `api/` — `WeightedCalculatorScreenEntry`, the tab's entry point.
- `impl/` — UIModels, screens, dialogs and Koin module.

## Together
Only `composeApp` uses them. It keeps one global list of weighted entries and grades the average with the selected scale.
