# feature/importer — import remote scales

## Map
- `api/` — `ImportScreenEntry`, the tab's entry point.
- `impl/` — UIModel, screen and Koin module.

## Together
Only `composeApp` uses them. Importing is how remote scales get into the local database that the other features read.
