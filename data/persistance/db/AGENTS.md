# :data:persistance:db — grade scales, weighted grades, rubrics and classes

## Purpose
Implements the DAO interfaces of `:core:domain` with SQLDelight on every platform. On the web it also copies, once, the data that earlier versions kept in `localStorage`; on Android, the data of the app that this one replaces on Google Play.

## Public surface
- `dbModule` — binds `GradeScaleDao`, `GradesDao`, `WeightedGradeDao`, `RubricDao`, `EvaluationDao`, `CriterionGradeDao`, `StudentDao`, `SchoolClassDao`, `DataExportDao`, `SharedCopyDao`.
- `SyncStore` (`:core:domain`, `entities.sync.store`) for the sync engine, also bound in `dbModule`.
- `DatabaseSchemaInitializer.initSchema()` (desktop startup), `DriverFactory`.
- Web: `WebDatabaseOpener.open()` → `WebDatabaseState`; no DAO may be used before it returns `Ready`.
- Android: `OldAppImport.run()` → `OldAppImportResult` (bound in `dbModule.android.kt`, started by `:composeApp`).

## How it works
- Schema and queries in `src/commonMain/sqldelight`; DAOs in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/daos`; wired by `sqlDaoModule`. `ClassesDaosContract` is their behaviour contract.
- Schema version 11 (migrations 1.sqm–10.sqm beside the `.sq` files). Android/iOS drivers create and migrate by themselves; desktop uses `PRAGMA user_version` in `DatabaseSchemaInitializer`.
- Database file `gradingscale.db`; desktop directory is AppDirs, or system property `gradingscale.db.dir`.
- iOS marks the whole `databases` directory as excluded from backup before the driver opens (#91): a mark on the file would not cover `-wal`/`-shm`, which SQLite recreates. Keep the database in that directory.
- The KStore DAOs that the web app used until #96 are removed; `store/` and `webmigration/` only read what they wrote.
- Damaged data (a value a model's `require` refuses, an unknown level mode) is left out, never thrown or deleted; only its kind, id and a text-free reason are logged (`damaged/`). One bad grade leaves out its whole scale.
- A criterion grade with an `exact_percent` outside `0.0..1.0` is not left out: it loads with `CriterionGrade.isDamaged` and is stored back unchanged. NaN is stored as NULL by SQL, which means "the level's own percent", so the web copy writes -1.0 instead.
- `GradeScaleDao.getStoredGradeScaleIds` includes damaged scales.
- **Data export** (`Export.sq`, `entities/daos/export`): raw `SELECT *` of every table with teacher data in one transaction, damaged rows included. A new column breaks the row mapper until it is exported. **A new table must be exported or added to the exclusions** in `DataExportSqlTest` (today `built_in_scales_created` and the sync tables; `sync_parked` holds server copies that the app could not use, and grades that were set aside: this device has their only copy, so they go into the export with the screen that shows them, #119 / #122). The web copy's `web_storage_migration` is excluded too, so items that copy skipped are not in the export.
- `built_in_scales_created` holds one row once the shipped scales were written (#97). `createBuiltInGradeScales` inserts them and the row in one transaction and does nothing when the row exists, so scales the user deleted never come back. 5.sqm sets it for every database that already holds data.
- 6.sqm gives the shipped scales of older versions their fixed ids (`builtin-<n>`, `builtin-<n>-<slot>`) in every table that names them. It recognises them by content, because an imported or edited scale can carry the same old id; whatever it does not recognise keeps its ids. It changes data only and may run again. The web copy runs it once more on the rows it copied, so it must stay correct on the newest schema: **the columns and tables it names can never be removed or renamed**, and its frozen content list describes released versions, not the current JSON.
- Writes return `Option`; `None` = refused or failed, and nothing is written (one transaction).
- **List order** (#98): grade scales, grades, rubrics, classes, students and evaluations are ordered by `sort_key`, then id, so the order is the same on every device. Never order them by `rowid`. Class members and criteria keep their `position`. `GradeScale.grades` comes in creation order, not by percentage: UI code uses `sortedGrades`.
- The insert queries make the key: creation time in ms, but always after the highest key of the table (a pasted list keeps its order, a clock set back does no harm). It is an order, not a date. Update queries never name `sort_key` or `source_share_id`, so an edited item keeps its place; a restored student is a new row, at the end. Old rows have their old `rowid` as key (7.sqm; `LegacyWebWriter` does the same for the web copy). The built-in scales get the same small keys (1–10, grades 1–158) on a new install, but only while `grade_scale` is empty; next to stored scales they are appended.
- `source_share_id` (`grade_scale`, `rubric`): the share an item was copied from, NULL for own items. Only `SharedCopyDaoImpl` and, for rows from the server, `SqlLocalRowWriter` write it; it is in the sync format and not in the domain models.
- **Imports** (#129, `ShareOrigin.sq`, 10.sqm): `SharedCopyDaoImpl.insert` writes scale, rubric (through `RubricSyncExecutor`), source ids and `share_origin` in one transaction and only inserts; a taken id or a vanished reused scale fails it. `share_origin` (country, city, time per share) is local only and has no capture trigger; `getImportedItems` lists a source without a row too.
- **Sync tables** (#107, `Sync.sq`, 8.sqm): `syncable` (local changes to send), `sync_batch`, `sync_row`, `sync_parked`, `sync_state`. The capture triggers below write `syncable`; everything else goes through `SqlSyncStore`, which `:core:sync` uses; nothing in the app starts that yet (#115). `collection` is a `SyncCollectionType.wireName`, `status` a `SyncableStatus` name, `k1..k3` raw ids in the order of `RowKey`, unused ones `''`.
- `sync_state` has exactly one row, on new and upgraded databases; `capture` 0 and mode `LOCAL_ONLY` mean "no account". Never delete that row.
- **Sync store** (#110, `entities/sync/store`, `SyncStore.sq`, `SyncRows.sq`): one `Sql*` class for each part of `SyncTransaction`. They throw where the contract says "fails the transaction" and `SqlSyncStore` turns that into `None`; a cancellation passes. `SqlLocalRows` reads columns, not models, so that a bad value is seen and not taken for a deleted row; only a damaged rubric has no item. The exception is `gradeScale`, which gives a model or `None`, for the rubric merge.
- **Rows from the server** (#111, `SyncApply.sq`): `SqlLocalRowWriter` with `RowUpserts`, `RowDeletes` and `UnsentBelow` writes past the DAOs, because their rules (roster sync, new `sort_key`, "class is in use") are for the teacher's own changes. It names every synced column: a new one goes into its update **and** insert there, and a new child table into `RowDeletes` and `UnsentBelow`. An evaluation that gets another rubric keeps its old grades here; the server has tombstones for them.
- **Repairs after a pull** (#113, `SyncReconcile.sq`, `SqlStoredRelations`): the queries over several tables; `:core:sync` decides what follows from them. SQLite 3.18 syntax, ordered by `sort_key` and id where the order reaches other devices.
- **Savepoints** (`SqlSavepoint`): one refused server row is undone with a real `SAVEPOINT`, the others stay.
- **Grades set aside** (#113, `SqlSetAsideGrades`) are in `sync_parked` with the reason `LOST_CRITERION` and the key `lost:` + server key. `:` occurs in no server key, so the server's row of the same cell has its own entry. `rev` is 0 and `app_version` empty; `body` is `SetAsideGradeBody` as JSON, with names of pupils. A query for server rows excludes the reason.
- **Never open a SQLDelight transaction inside `SyncStore.transaction`** (every DAO write does): if the inner one fails, the outer one is rolled back at its end, and `ROLLBACK TO` does not take that back. So the store uses `RubricSyncExecutor.writeRubric` / `removeRubric`, which open none, and generated queries.
- What the store contract calls "fails the transaction" is thrown as `FailedTransaction` (`failTransactionUnless`), never with `check` or `require`: a savepoint takes every other exception for a refused row.
- Desktop: `busy_timeout` is 10 s (`createJvmSqliteProperties`), because a save waits while a page of server rows is written, and the driver's 3 s would fail it.
- A unique index allows one `PENDING` syncable per row. So a `SENDING` entry that goes back to `PENDING` is deleted instead when the row was edited meanwhile and has an unsent entry already (`Outbox.release`).
- **Change capture** (#107, `SyncCapture.sq`, 9.sqm): triggers on the twelve synced tables mark every changed row in `syncable`, inside the write that changes it, so no DAO knows about sync. They only name a key; the view `sync_mark` with its trigger decides: nothing while `sync_state.capture` is 0, else one `PENDING` entry per row, however often it changes. Entries that were sent stay beside it.
  - Capture is off everywhere until #116 turns it on, so seeding, migrations and the web copy record nothing. `setCapture` is the switch: call it inside the transaction it is meant for and check that it changed one row (without the `sync_state` row nothing is recorded).
  - Inserts and deletes always mark, cascaded deletes too; an update only if a column differs. Criteria, levels and descriptors mark their rubric. A changed key marks the old and the new key. One exception: never `REPLACE` a `criterion`, because a move to another rubric would not mark the old one.
  - Written again without a change and still marked: a rubric (its levels and descriptors are replaced) and a criterion grade (`INSERT OR REPLACE`).
  - A real change replaces a `FAILED` entry. Saving the row unchanged does not retry it; a retry needs its own action.
  - A new column of a synced table goes into its update trigger, or its changes are lost silently. A new writing DAO method gets a test in `ChangeCaptureDaoTest`.
- Never `INSERT OR REPLACE` a row that has children (cascade wipes rosters and grades) or a `sort_key` (it would move to the end): update, else insert (`updateOrInsertGrade`). Weighted grades are not synced and have no `sort_key`: their query orders by `rowid`, so the same rule holds for them.
- Delete children explicitly: SQLDelight notifies only the named tables and direct cascades, so observers would go stale.
- `SchoolClassDao` changes a stored class only through `addMembers`, `removeMembers`, `renameClass`, `setClassArchived` (#114): each is one transaction and writes only the rows it changes, none for a no-op, because sync counts a written row as a local change (`ClassCommandWritesSqlTest`). `upsertClass` sets the exact member list and renumbers positions: new classes only. `restoreClass` (undo of a deletion) checks that the id is free and writes in one transaction (#111).
- Roster of an evaluation = class members ∪ graded leavers (`leftClass`), synced in the same transaction as membership changes. Its class never changes; switching its rubric deletes its grades.
- Grades and descriptors target leaf criteria only; grades only students on the roster.
- Flows over the rubric tables are triggered by the `observeRubricTables` query in the Rubric.sq file.

## The replaced app (`oldapp/`, Android, #222)
- "Grading Scale" up to 0.17 (`de.felixlf.gradingscale`, the package of this app) kept a Room database `grade_in_scale_database`, schema version 2: `GradeScale(id, gradeScaleName, gradeScaleId)`, `Grade(id, namedGrade, percentage, nameOfScale, …)` joined by `nameOfScale = gradeScaleId` (the scale's first name; a rename changed `gradeScaleName` only), `WeightedGrade(id, percentage, weight, scaleId)` for its single calculation.
- **Never write to or delete that file.** It is read from a copy (with `-wal`), because opening can change a database and Android deletes one it finds corrupt. It is the fallback if the import is wrong.
- Rows and the marker table `old_app_import` (outside the schema) commit together; a failure leaves nothing and the next start tries again. Scales are appended after the stored ones, ids are kept, except an edited shipped scale (same ids on every install): it gets new ones.
- `OldDefaultScales` is frozen: a shipped scale of the old app that was never edited is skipped, because the built-in ones hold it. Grades without a scale are left out; values out of range are clamped and counted.

## Web (`src/wasmJsMain`, `webmigration/`)
- Driver: `WasmJsDriverFactory`, SQLite in a worker on OPFS (`gradingscale.db`), foreign keys on, rollback journal. It creates and migrates the schema itself; `DatabaseSchemaInitializer` does not run on web.
- One tab at a time: `WebDatabaseOpenerImpl` takes the Web Lock `gradingscale-db` before the driver exists and never releases it. A second tab waits and continues when the first closes; `open` reports both the wait and the lock, so its screen goes back to loading.
- No OPFS, Web Locks or secure origin (private windows, plain http): `CannotStore`.
- **Never write, rename or delete the keys `grading_scale_grade_scales`, `grading_scale_weighted_grades`, `grading_scale_rubrics`.** They are the user's only fallback. Read them with raw `getItem` (the KStore codec moves unreadable text).
- Copy (`LegacyWebMigration`): rows and the marker table `web_storage_migration` in one transaction, so a failure or a closed tab leaves nothing and the next start copies again. The marker is not part of the SQLDelight schema; it keeps the counts and a print (length and FNV-1a 64) of each copied text.
- Unreadable document (not JSON, root not an object, a list that is not an array): nothing is written and the start fails. A bad item is left out, counted and reported; a damaged rubric or scale is copied as rows that the DAOs hide; a scale that cannot be decoded keeps its id as an empty row with 0 points, so nothing else takes that id. After the rows, the copy marks the shipped scales as created if a grade scale document exists (also one with an empty list), and runs 6.sqm for their ids. The rows are inserted in list order and then get their `rowid` as `sort_key`; 7.sqm itself must never run here. `<key>_corrupt*` backups are not imported.
- The legacy format is frozen: `webmigration/Legacy*`, `store/` and `LegacyWebFixtures` describe what released versions wrote. Do not change them to follow the current models, and give any new field there a default.
- `@sqlite.org/sqlite-wasm` is pinned to 3.54 in the root build file (3.53 corrupts the database, 3.55 is not bundled); `SqliteWasmVersionTest` reads the yarn lock, because CI builds no Wasm. After a change: `./gradlew kotlinWasmUpgradeYarnLock`.
- Web pre-classes data: `RubricStoreMigration` upgrades it during the copy, with the same rules and ids as migration 4.sqm.

## Depends on / used by
- Depends on `:core:domain`, SQLDelight, Napier, AppDirs (JVM); Wasm also on sqldelight-androidx-driver (OPFS) and `:data:persistance:wasmjs-storage` (raw `localStorage` access).
- `jvmTest` only: `:core:sync` and `:tools:fake-sync`, because the engine is tested here against real SQL (`SyncWorld`). For sending: `PushSupport`, `StoppableTransport` and `FailingDriver.writesLeft`, which stop a worker at any request or write. For pulls: `PullTestDevice`, whose `changesOf` names everything a pull changed, with `ServerAccount` as the other devices. Both halves are the real ones, also behind each other: `PushAndPullTest` and `TwoDevicesTest` run them on two devices, `SyncRoundTest` in the order of a whole round.
- Used by `:composeApp`; DAOs are consumed by the repositories in `:core:usecases:impl`.

## Verify
- `./gradlew :data:persistance:db:jvmTest :data:persistance:db:testAndroidHostTest` (SQL DAO, migration and web-copy tests are in `src/jvmTest`; the reader of the old web data is tested in `src/commonTest`).
- The web driver, lock and start order have no automated test: check them in a browser against `:composeApp:wasmJsBrowserDistribution`.
- `./gradlew :data:persistance:db:compileTestKotlinWasmJs` — CI compiles no Wasm; the Wasm test task is disabled, so a test under `src/wasmJsTest` would never run.
- `./gradlew :data:persistance:db:pitestJvm` (default target only `JoinGradeScaleMapper`), `:data:persistance:db:koverXmlReportJvm`.

## Gotchas and open work
- Schema change: edit the `.sq`, add the next migration (11.sqm), update the version assertions in `ClassesMigrationSqlTest`, `SqlDaosReliabilityTest`, `BuiltInScaleIdMigrationTest`, `SortKeyMigrationTest` and `SyncTablesTest`. A released migration is never edited, and that holds for its triggers: a fix is a new migration. Keep `LegacyWebMigration` calling exactly 6.sqm (versions 6 to 7).
- The capture triggers run during migrations. Rules from 10.sqm on:
  - One that rewrites synced rows says whether that must be uploaded. If not, it starts with `UPDATE sync_state SET capture = 0` and ends with `UPDATE sync_state SET capture = (mode <> 'LOCAL_ONLY')`.
  - One that drops or rebuilds a synced table does the same even if it changes no row: with foreign keys on, `DROP TABLE` cascades and the delete triggers would record tombstones. It creates the three triggers of the table again, because `DROP TABLE` removes them silently.
  - One that adds a synced column replaces the update trigger of that table. Prefer `ADD COLUMN` to a rebuild.
  - Never rebuild `syncable` or `sync_state` with `RENAME`: copy the rows aside, `DROP TABLE`, `CREATE TABLE` under the same name, copy back, create the indexes again (`sync_state` needs its one row back). Never leave a migration without `sync_mark` and its trigger: every write to a synced table would fail, also with capture off.
- Migrations run with foreign keys off on Android (enabled in `onOpen`) and on elsewhere; use SQLite 3.18 syntax only (the SQLDelight dialect in use; minSdk 29 ships 3.22).
- Not covered by the damaged-data handling: a non-numeric `criterion_grade` value or a bad `weighted_grade` value in the database. SQLite reads TEXT in a REAL column as a number (and throws on a bad weighted grade). The web copy never writes one.
- `LegacyJson` and `RubricStoreJsonTest` repeat the flags of `StorageConfig.defaultJson`, which wrote the old web data; its rubric store also wrote NaN and ±∞.
- SQL tests use `SqlTestDispatchers` (one thread); the in-memory driver otherwise loses flow notifications.
- Large id lists are chunked to 999 in `getGradesForEvaluations` (old Android SQLite limit).
