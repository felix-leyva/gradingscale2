# :data:persistance:wasmjs-storage — localStorage codec for KStore (web)

## Purpose
Lets KStore persist `@Serializable` documents in the browser's `localStorage`.

## Public surface
- `PersistentStoreFactory.create(default, serializer, storageKey, config)` → `KStore<T>` — the entry point others use.
- `StorageConfig` (`enableLogging`, `clearOnError`, `json`), `WasmJsStorageCodec<T>`.
- `KeyValueStorage` (test seam), `expect object WasmJsStorage` (actual in `src/webMain`).
- `StorageUtils.Keys`: `GRADE_SCALES`, `WEIGHTED_GRADES`, `PREFERENCES`, `RUBRICS`, and `INSTALLATION_ID` (plain text, no KStore document). `StorageUtils.replacedKeys`: the keys of the old data and their backups, without the preferences and the installation id.

## How it works
- `WasmJsStorage` names every key to the browser through `StorageUtils.browserKey`: unchanged in production, `dev_…` in development (#374), so callers use `StorageUtils.Keys` only. `clear()` empties both.
- One JSON string per key; `encode(null)` removes the key.
- `encode` rethrows storage or serialization errors (callers turn them into `None`).
- `decode` never fails on bad data: missing, empty or unreadable storage → `null` (KStore then uses the default).
- Undecodable text with `clearOnError`: the key is removed and the text is saved as `<key>_corrupt`, later ones as `<key>_corrupt_2` (the newest). This is the only copy of the user's data, because the next save overwrites the key. The original is removed first, since both may not fit the quota; if the backup write fails, it is put back.
- Default `Json`: encodes defaults, ignores unknown keys, lenient, compact. It refuses NaN and ±∞. The former web rubric store allowed them, so the copy of the old web data in `:data:persistance:db` reads them.

## Depends on / used by
- Depends only on KStore, kotlinx-serialization and coroutines (no project modules).
- Used by the `wasmJsMain` code of `:data:persistance:sharedprefs` (preferences store, installation id) and of `:data:persistance:db`, which calls `WasmJsStorage.getItem` to copy the old web data into SQL and `removeItem` on `replacedKeys` when the teacher removes all data from the device (#123). The data keys of that old data must never be written again (`db/AGENTS.md`).

## Verify
- `./gradlew :data:persistance:wasmjs-storage:wasmJsNodeTest` (`src/commonTest`, with a fake `KeyValueStorage`).
- `./gradlew :data:persistance:wasmjs-storage:jsBrowserTest` needs a browser; the Wasm browser test task is disabled.
- CI runs none of these: the module has no JVM or Android target.

## Gotchas and open work
- Plain Kotlin Multiplatform plugin, not a `/build-logic` convention plugin: only `js` and `wasmJs` targets (the app itself builds only `wasmJs`).
- Changing a key in `StorageUtils.Keys` or a serialized shape orphans data already in users' browsers.
- `enableLogging` defaults to true and prints with `println`.
- `README.md` is stale where it says Android/iOS/JVM throw `UnsupportedOperationException`: there are no such targets.
