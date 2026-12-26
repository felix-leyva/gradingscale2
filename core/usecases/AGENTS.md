# core/usecases — application operations

## Map
- `api/` — `fun interface` use cases, read models and export contracts. Features depend on this only.
- `impl/` — internal repositories, use cases and formatters behind `usecasesModule`. Only `composeApp` depends on it.

## Shared rules
- No Koin in `api`; every binding lives in `impl`.
- A new use case needs the interface in `api`, the class in `impl` and its binding in `usecasesModule`.
- Tests are in `impl`.
