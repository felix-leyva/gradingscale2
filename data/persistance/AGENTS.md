# data/persistance — local storage

## Map
- `db/` — grade scales, weighted grades, rubrics, evaluations, classes: SQLDelight on Android, iOS and desktop, KStore on web.
- `sharedprefs/` — user preferences as a KStore JSON document.
- `wasmjs-storage/` — `localStorage` codec for the web stores, with a backup of unreadable data.

## Shared rules
- The web build never uses SQL: a behaviour change in `db` goes into both backends.
- Stored data is real user data (pupil names, grades). Keep old data readable: add migrations, and give new serialized fields defaults.
