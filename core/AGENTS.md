# core — shared layers

## Map
- `domain/` — pure models, grading and rubric math, the ports (DAOs, API, platform services), the server format of synced rows and the ports of the sync engine (server, database).
- `sync/` — the sync engine: what a device sends (#110) and takes over (#111), with the merge of a rubric that two devices changed (#112) and the repairs of what spans several rows (#113), the worker that decides when (#115), and the first sign-in that gives the data of a device its account (#116). `:composeApp` starts the worker, only with the release switch on; it does not bind the first sign-in yet.
- `usecases/` — the features' only door to stored data: `api` (contracts) and `impl` (repositories and use cases).
- `presentation/` — `UIModel`, `UiText` and the legacy Molecule `StateProducer`.
- `ui/` — theme, shared composables, all string resources, shipped grade scales.

## How they fit
`domain` is at the bottom. `sync`, `usecases/*` and `presentation` build on it; `ui` uses `domain` and `presentation`. No `core` module depends on a feature or a `data` module.

## Shared rules
- Code that two features need goes here, not into one feature.
- A change in `domain` or `presentation` reaches most of the app: run the full CI command from the root file.
