# :data:persistance:db — grade scales, weighted grades, rubrics and classes

## Purpose
Implements the DAO interfaces of `:core:domain` twice: SQLDelight (Android, iOS, desktop) and KStore over `localStorage` (web).

## Public surface
- `dbModule` — binds `GradeScaleDao`, `GradesDao`, `WeightedGradeDao`, `RubricDao`, `EvaluationDao`, `CriterionGradeDao`, `StudentDao`, `SchoolClassDao`.
- `DatabaseSchemaInitializer.initSchema()` (desktop startup), `DriverFactory`.

## How it works
- SQL: schema and queries in `src/commonMain/sqldelight`; DAOs in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/daos`; wired by `sqlDaoModule`.
- KStore: DAOs in `src/commonMain/kotlin/de/felixlf/gradingscale2/daosimpl` (pure `*StoreMutations`) over `src/commonMain/kotlin/de/felixlf/gradingscale2/store`; in `commonMain` (so tested on JVM), wired only in `src/wasmJsMain/kotlin/de/felixlf/gradingscale2/dbModule.wasmJs.kt`. Rubrics, evaluations, grades, students and classes are one document (`RubricStoreData`).
- Every behaviour change goes into both backends; `ClassesDaosContract` runs against both.
- Writes return `Option`; `None` = refused or failed, and nothing is written (one transaction).
- Never `INSERT OR REPLACE` a row that has children (cascade wipes rosters and grades): update, else insert.
- Delete children explicitly: SQLDelight notifies only the named tables and direct cascades, so observers would go stale.
- Roster of an evaluation = class members ∪ graded leavers (`leftClass`), synced in the same transaction as membership changes. Its class never changes; switching its rubric deletes its grades.
- Grades and descriptors target leaf criteria only; grades only students on the roster.
- Flows over the rubric tables are triggered by the `observeRubricTables` query in the Rubric.sq file.
- Schema version 5 (migrations 1.sqm–4.sqm beside the `.sq` files). Android/iOS drivers create and migrate by themselves; desktop uses `PRAGMA user_version` in `DatabaseSchemaInitializer`.
- Web legacy data: `RubricStoreMigration` upgrades on every read, with the same rules and ids as migration 4.sqm.
- Database file `gradingscale.db`; desktop directory is AppDirs, or system property `gradingscale.db.dir`.
- iOS marks the whole `databases` directory as excluded from backup before the driver opens (#91): a mark on the file would not cover `-wal`/`-shm`, which SQLite recreates. Keep the database in that directory.

## Depends on / used by
- Depends on `:core:domain`, SQLDelight, KStore, AppDirs (JVM), `:data:persistance:wasmjs-storage` (Wasm).
- Used by `:composeApp`; DAOs are consumed by the repositories in `:core:usecases:impl`.

## Verify
- `./gradlew :data:persistance:db:jvmTest :data:persistance:db:testAndroidHostTest` (SQL DAO and migration tests are in `src/jvmTest` only).
- `./gradlew :data:persistance:db:compileTestKotlinWasmJs` — CI compiles no Wasm; the Wasm test task is disabled, so `src/wasmJsTest` never runs.
- `./gradlew :data:persistance:db:pitestJvm` (default target only `JoinGradeScaleMapper`), `:data:persistance:db:koverXmlReportJvm`.

## Gotchas and open work
- Schema change: edit the `.sq`, add migration 5.sqm, update the version assertions in `ClassesMigrationSqlTest`.
- Migrations run with foreign keys off on Android (enabled in `onOpen`) and on elsewhere; use SQLite 3.18 syntax only (minSdk 26).
- Give every new `RubricStoreData` field a default: undecodable web data is moved to a backup key and the app starts empty. `RubricStoreJsonTest` copies the web `Json` settings by hand.
- SQL tests use `SqlTestDispatchers` (one thread); the in-memory driver otherwise loses flow notifications.
- Large id lists are chunked to 999 in `getGradesForEvaluations` (old Android SQLite limit).
