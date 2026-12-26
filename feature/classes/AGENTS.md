# feature/classes — classes and students

## Map
- `api/` — routes and entries, including two windows used from other screens.
- `impl/` — UIModels, screens, windows and Koin module.

## Together
Only `composeApp` uses them. Rubric screens open the New class and Edit class windows through lambdas that `composeApp` passes in.
