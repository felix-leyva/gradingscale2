# feature/gradescales — grade scale editor

## Map
- `api/` — `GradeScaleScreenEntry`, the tab's entry point.
- `impl/` — UIModels, screens, dialogs and Koin module.

## Together
Only `composeApp` uses them. Deleting a scale also copies its levels into rubrics that use it (done by the use case in `core/usecases/impl`).
