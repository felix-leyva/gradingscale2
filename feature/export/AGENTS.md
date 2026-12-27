# feature/export — "Export my data"

## Map
- `api/` — the window as one entry for `composeApp`.
- `impl/` — UI model, screens and Koin module.

## Together
Saves the teacher's data as files (#134): everything as JSON, the grades as CSV. The use cases of `core/usecases` build the files, `composeApp` saves them per platform behind the port `ExportFileSaver` (`core/domain`). It needs no account and is **not** behind the release switch: with the switch off `composeApp` offers it with its own button, with accounts it is reached from the account window. The app cannot read the files back, and the window says so.
