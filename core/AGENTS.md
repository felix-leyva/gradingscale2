# core — shared layers

## Map
- `domain/` — pure models, grading and rubric math, the ports (DAOs, API, platform services), the server format of synced rows and the sync transport port.
- `usecases/` — the features' only door to stored data: `api` (contracts) and `impl` (repositories and use cases).
- `presentation/` — `UIModel`, `UiText` and the legacy Molecule `StateProducer`.
- `ui/` — theme, shared composables, all string resources, shipped grade scales.

## How they fit
`domain` is at the bottom. `usecases/*` and `presentation` build on it; `ui` uses `domain` and `presentation`. No `core` module depends on a feature or a `data` module.

## Shared rules
- Code that two features need goes here, not into one feature.
- A change in `domain` or `presentation` reaches most of the app: run the full CI command from the root file.
