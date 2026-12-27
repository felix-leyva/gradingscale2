# data/persistance — local storage

## Map
- `db/` — grade scales, weighted grades, rubrics, evaluations, classes: SQLDelight on every platform (web: SQLite on OPFS).
- `sharedprefs/` — user preferences as a KStore JSON document.
- `wasmjs-storage/` — `localStorage` codec for the web preferences, with a backup of unreadable data.

## Shared rules
- `db` has one set of DAOs, the SQL ones. The web data that lived in `localStorage` before is copied into SQL once and then left alone until the teacher removes all data (see `db/AGENTS.md`).
- Stored data is real user data (pupil names, grades). Keep old data readable: add migrations, and give new serialized fields defaults.
