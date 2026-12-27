# :core:usecases:impl — Use cases, repositories and export formatters

## Purpose
Implements `:core:usecases:api` on top of the DAO and API ports of `:core:domain`; holds the app's repositories.

## Public surface
- `usecasesModule` in `src/commonMain/kotlin/de/felixlf/gradingscale2/core/usecases/di/UsecasesModule.kt` is the entry point; it binds every repository, use case and formatter as `single`. Everything else is `internal`.

## How it works
Sources are in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/`: subpackages `repositories`, `usecases` (with `classes`, `rubric`, `sharing`), `features.export`.
- Flow: use case → repository → DAO / `GradeScaleApi`. Most DB flows retry with `retryTransientErrors` (logs, backs off up to 5 s, forever); `GradesRepository`, `WeightedGradesRepository` and `PreferencesRepository` pass DAO flows through.
- Because reads can retry forever, every write that depends on a read uses `ReadCap.firstOf` (5 s, null on timeout) and then writes nothing. Use it in new writes. A timeout is never read as "empty"; where `null` means "not stored", map to `Option` first.
- `GradeScaleRepository.gradeScales` and `RubricRepository.rubrics` are shared (`WhileSubscribed`, replay expires at once).
- Classes are changed by single commands (`addMembers`, `removeMembers`, `renameClass`, `setClassArchived`), never by writing back a list that was read before, so a change stored by others (sync) stays (#114). `upsertClass` writes the exact list and is for new classes only; undo of a deletion goes through `restoreClass`, which checks "does not exist" inside the DAO's transaction (#111), so a class that sync brought back keeps its members. `SchoolClassRepository` serialises class writes with a `Mutex` so `deleteClass` returns what it deleted; `StudentDao.deleteStudent`/`restoreStudent` bypass it (accepted race).
- `GetAllGradeScalesUseCaseImpl` creates the shipped scales from `GradeScaleGenerator` once per database (`areBuiltInGradeScalesCreated`), skipping stored ids so that a damaged scale is never overwritten. An empty list is therefore a normal state. If the state cannot be read, nothing is written and the next collection tries again.
- `GetLastSelectedGradeScaleIdUseCaseImpl` reads a saved id `"0"`..`"9"` of a version before #97 as `builtin-<n>` if only that one is stored; the preference itself is not rewritten.
- User-created and imported scales get random UUID ids, because rubrics keep the id of a deleted scale.
- `ImportSharedItemUseCaseImpl` (#129) reads the share again (a stopped one gives `NotRead(NotFound)`), plans with `SharedCopyPlanner` on the stored scales and their sources, and writes once through `SharedCopyRepository`. If the stored items cannot be read, nothing is written.
- `GetImportedItemsUseCaseImpl` is empty without `SharingAvailability`: screens take provenance only from it, so a release which hides sharing shows none.
- `DeleteGradeScaleUseCaseImpl` first copies the levels into affected `OnePerGrade` rubrics (`Rubric.deletedScaleLevels`).
- `EvaluationResultsBuilder` is the only path from stored grades to results, shared by the detail and progress use cases; it returns null when rubric or scale is missing or out of step.
- `GetEvaluationProgressUseCaseImpl` computes many evaluations with one grade query, on `DispatcherProvider.io`.
- `SetCriterionGradeUseCaseImpl` refuses a damaged grade. Student restore and rubric-edit moves write through the repository and copy stored values unchanged.
- `SaveEditedRubricUseCaseImpl` returns the grades the save pruned and re-inserts `restoreGrades` one by one.
- It does not undo changes stored by others while the editor was open (#114): `EditedRubricMerge` writes the editor's copy as it is while storage still holds `base`, else merges three ways (`RubricThreeWayMerge`). Known losses: text the editor typed on a criterion or level removed elsewhere is dropped; if the editor changed the criteria tree, its tree wins and a criterion added elsewhere goes with its grades; a change stored between the read and the write is overwritten (two transactions).
- Name sorting for class screens is in `StudentClassIndex` (domain `NameOrder`).
- Data export: the JSON comes from `DataExportRepository` (raw tables, damaged rows included); the grades CSV comes from the normal repositories, so it shows what the app shows. It is not one snapshot, and each read is capped by `ReadCap`. `GetExportSummaryUseCaseImpl` only counts what the JSON will hold.
- CSV text cells go through `SpreadsheetTextGuard` (formulas, date-like conversion, and triggers behind the other dialect's delimiter); `CsvWriter` formats the numbers itself. A new column with stored text is a `CsvCell.Text`.

## Depends on / used by
- Depends on `:core:domain`, `:core:usecases:api`, Koin, Napier. Used only by `:composeApp`.
- Needs from outside at runtime: DAOs, `GradeScaleApi`, `SharedCatalog` and `SharingAvailability` (`:data:*`), `GradeScaleGenerator` (`:core:ui`), `DispatcherProvider` (`:composeApp`).

## Verify
- `./gradlew :core:usecases:impl:jvmTest :core:usecases:impl:testAndroidHostTest` (tests and `Fake*` DAOs in `src/commonTest`).
- `./gradlew :composeApp:compileKotlinJvm` checks the Koin graph.
- `./gradlew :core:usecases:impl:pitestJvm` for mutation; `./gradlew :core:usecases:impl:ktlintCheck` (exits 0 even with violations).

## Gotchas and open work
- `UpdateGradeScaleUseCaseImpl` keeps the stored total points (an imported scale may not have 10) and ignores `defaultGradeName`.
- `GradeScaleRepositoryImpl` defaults its `scope` (no dispatcher); the harness di-koin doc forbids defaults on injected constructors.
- `TrackErrorUseCaseImpl` only logs (TODO: tracker service).
- `Mock*Dao` files in the tests are hand-written fakes, not a mocking library.
