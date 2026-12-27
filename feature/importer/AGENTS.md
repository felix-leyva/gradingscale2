# feature/importer — import public scales, find shared scales and rubrics

## Map
- `api/` — `ImporterScreenEntry`, the tab's entry point, and `ImportPlace` (part and country).
- `impl/` — UIModels, screens and Koin module.

## Together
Only `composeApp` uses them. Importing is how remote scales get into the local database that the other features read. A shared item is imported as the teacher's own copy (#129); showing the copy is up to `composeApp`, which the entry tells through `onImported` and `onOpenCopy`.
