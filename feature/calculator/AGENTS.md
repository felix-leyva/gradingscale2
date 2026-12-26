# feature/calculator — grade calculator

## Map
- `api/` — `CalculatorScreenEntry`, the tab's entry point.
- `impl/` — UIModel, screen and Koin module.

## Together
Only `composeApp` uses them. The last selected scale id is stored in preferences and shared with `gradescales` and `weightedcalculator`; it is read once when the screen is created.
