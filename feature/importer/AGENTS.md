# feature/importer — import public scales, find shared scales and rubrics

## Map
- `api/` — `ImporterScreenEntry`, the tab's entry point, and `ImportPlace` (part and country).
- `impl/` — UIModels, screens and Koin module.

## Together
Only `composeApp` uses them. Importing is how remote scales get into the local database that the other features read. Shared items can only be looked at so far; importing them is #129.
