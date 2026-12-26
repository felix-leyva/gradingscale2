# :data:persistance:db — grade scales, weighted grades, rubrics and classes

## Purpose
Implements the DAO interfaces of `:core:domain` with SQLDelight on every platform. On the web it also copies, once, the data that earlier versions kept in `localStorage`.

## Public surface
- `dbModule` — binds `GradeScaleDao`, `GradesDao`, `WeightedGradeDao`, `RubricDao`, `EvaluationDao`, `CriterionGradeDao`, `StudentDao`, `SchoolClassDao`.
- `DatabaseSchemaInitializer.initSchema()` (desktop startup), `DriverFactory`.
- Web: `WebDatabaseOpener.open()` → `WebDatabaseState`; no DAO may be used before it returns `Ready`.

## How it works
- Schema and queries in `src/commonMain/sqldelight`; DAOs in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/daos`; wired by `sqlDaoModule`. `ClassesDaosContract` is their behaviour contract.
- Schema version 7 (migrations 1.sqm–6.sqm beside the `.sq` files). Android/iOS drivers create and migrate by themselves; desktop uses `PRAGMA user_version` in `DatabaseSchemaInitializer`.
- Database file `gradingscale.db`; desktop directory is AppDirs, or system property `gradingscale.db.dir`.
- iOS marks the whole `databases` directory as excluded from backup before the driver opens (#91): a mark on the file would not cover `-wal`/`-shm`, which SQLite recreates. Keep the database in that directory.
- The KStore DAOs that the web app used until #96 are removed; `store/` and `webmigration/` only read what they wrote.
- Damaged data (a value a model's `require` refuses, an unknown level mode) is left out, never thrown or deleted; only its kind, id and a text-free reason are logged (`damaged/`). One bad grade leaves out its whole scale.
- A criterion grade with an `exact_percent` outside `0.0..1.0` is not left out: it loads with `CriterionGrade.isDamaged` and is stored back unchanged. NaN is stored as NULL by SQL, which means "the level's own percent", so the web copy writes -1.0 instead.
- `GradeScaleDao.getStoredGradeScaleIds` includes damaged scales.
- `built_in_scales_created` holds one row once the shipped scales were written (#97). `createBuiltInGradeScales` inserts them and the row in one transaction and does nothing when the row exists, so scales the user deleted never come back. 5.sqm sets it for every database that already holds data.
- 6.sqm gives the shipped scales of older versions their fixed ids (`builtin-<n>`, `builtin-<n>-<slot>`) in every table that names them. It recognises them by content, because an imported or edited scale can carry the same old id; whatever it does not recognise keeps its ids. It changes data only and may run again. The web copy runs it once more on the rows it copied, so it must stay correct on the newest schema: **the columns and tables it names can never be removed or renamed**, and its frozen content list describes released versions, not the current JSON.
- Writes return `Option`; `None` = refused or failed, and nothing is written (one transaction).
- Never `INSERT OR REPLACE` a row that has children (cascade wipes rosters and grades): update, else insert.
- Weighted grades are listed in the order added: the query orders by `rowid`, so an upsert updates in place (update, else insert).
- Delete children explicitly: SQLDelight notifies only the named tables and direct cascades, so observers would go stale.
- Roster of an evaluation = class members ∪ graded leavers (`leftClass`), synced in the same transaction as membership changes. Its class never changes; switching its rubric deletes its grades.
- Grades and descriptors target leaf criteria only; grades only students on the roster.
- Flows over the rubric tables are triggered by the `observeRubricTables` query in the Rubric.sq file.

## Web (`src/wasmJsMain`, `webmigration/`)
- Driver: `WasmJsDriverFactory`, SQLite in a worker on OPFS (`gradingscale.db`), foreign keys on, rollback journal. It creates and migrates the schema itself; `DatabaseSchemaInitializer` does not run on web.
- One tab at a time: `WebDatabaseOpenerImpl` takes the Web Lock `gradingscale-db` before the driver exists and never releases it. A second tab waits and continues when the first closes; `open` reports both the wait and the lock, so its screen goes back to loading.
- No OPFS, Web Locks or secure origin (private windows, plain http): `CannotStore`.
- **Never write, rename or delete the keys `grading_scale_grade_scales`, `grading_scale_weighted_grades`, `grading_scale_rubrics`.** They are the user's only fallback. Read them with raw `getItem` (the KStore codec moves unreadable text).
- Copy (`LegacyWebMigration`): rows and the marker table `web_storage_migration` in one transaction, so a failure or a closed tab leaves nothing and the next start copies again. The marker is not part of the SQLDelight schema; it keeps the counts and a print (length and FNV-1a 64) of each copied text.
- Unreadable document (not JSON, root not an object, a list that is not an array): nothing is written and the start fails. A bad item is left out, counted and reported; a damaged rubric or scale is copied as rows that the DAOs hide; a scale that cannot be decoded keeps its id as an empty row with 0 points, so nothing else takes that id. After the rows, the copy marks the shipped scales as created if a grade scale document exists (also one with an empty list), and runs 6.sqm for their ids. `<key>_corrupt*` backups are not imported.
- The legacy format is frozen: `webmigration/Legacy*`, `store/` and `LegacyWebFixtures` describe what released versions wrote. Do not change them to follow the current models, and give any new field there a default.
- `@sqlite.org/sqlite-wasm` is pinned to 3.54 in the root build file (3.53 corrupts the database, 3.55 is not bundled); `SqliteWasmVersionTest` reads the yarn lock, because CI builds no Wasm. After a change: `./gradlew kotlinWasmUpgradeYarnLock`.
- Web pre-classes data: `RubricStoreMigration` upgrades it during the copy, with the same rules and ids as migration 4.sqm.

## Depends on / used by
- Depends on `:core:domain`, SQLDelight, Napier, AppDirs (JVM); Wasm also on sqldelight-androidx-driver (OPFS) and `:data:persistance:wasmjs-storage` (raw `localStorage` access).
- Used by `:composeApp`; DAOs are consumed by the repositories in `:core:usecases:impl`.

## Verify
- `./gradlew :data:persistance:db:jvmTest :data:persistance:db:testAndroidHostTest` (SQL DAO, migration and web-copy tests are in `src/jvmTest`; the reader of the old web data is tested in `src/commonTest`).
- The web driver, lock and start order have no automated test: check them in a browser against `:composeApp:wasmJsBrowserDistribution`.
- `./gradlew :data:persistance:db:compileTestKotlinWasmJs` — CI compiles no Wasm; the Wasm test task is disabled, so a test under `src/wasmJsTest` would never run.
- `./gradlew :data:persistance:db:pitestJvm` (default target only `JoinGradeScaleMapper`), `:data:persistance:db:koverXmlReportJvm`.

## Gotchas and open work
- Schema change: edit the `.sq`, add migration 7.sqm, update the version assertions in `ClassesMigrationSqlTest` and `SqlDaosReliabilityTest`. Keep `LegacyWebMigration` calling exactly 6.sqm (versions 6 to 7).
- Migrations run with foreign keys off on Android (enabled in `onOpen`) and on elsewhere; use SQLite 3.18 syntax only (the SQLDelight dialect in use; minSdk 29 ships 3.22).
- Not covered by the damaged-data handling: a non-numeric `criterion_grade` value or a bad `weighted_grade` value in the database. SQLite reads TEXT in a REAL column as a number (and throws on a bad weighted grade). The web copy never writes one.
- `LegacyJson` and `RubricStoreJsonTest` repeat the flags of `StorageConfig.defaultJson`, which wrote the old web data; its rubric store also wrote NaN and ±∞.
- SQL tests use `SqlTestDispatchers` (one thread); the in-memory driver otherwise loses flow notifications.
- Large id lists are chunked to 999 in `getGradesForEvaluations` (old Android SQLite limit).
