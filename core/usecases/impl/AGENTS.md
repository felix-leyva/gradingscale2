# :core:usecases:impl — Use cases, repositories and export formatters

## Purpose
Implements `:core:usecases:api` on top of the DAO and API ports of `:core:domain`; holds the app's repositories.

## Public surface
- `usecasesModule` in `src/commonMain/kotlin/de/felixlf/gradingscale2/core/usecases/di/UsecasesModule.kt` is the entry point; it binds every repository, use case and formatter as `single`. Everything else is `internal`.

## How it works
Sources are in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/`: subpackages `repositories`, `usecases` (with `account`, `classes`, `rubric`, `sharing`, `sync`), `features.export`.
- Flow: use case → repository → DAO / `GradeScaleApi`. Most DB flows retry with `retryTransientErrors` (logs, backs off up to 5 s, forever); `GradesRepository`, `WeightedGradesRepository` and `PreferencesRepository` pass DAO flows through. The use cases for seen help marks (#351) call `SeenCoachMarksDao` without a repository: there is nothing to add.
- Because reads can retry forever, every write that depends on a read uses `ReadCap.firstOf` (5 s, null on timeout) and then writes nothing. Use it in new writes. A timeout is never read as "empty"; where `null` means "not stored", map to `Option` first.
- `GradeScaleRepository.gradeScales` and `RubricRepository.rubrics` are shared (`WhileSubscribed`, replay expires at once).
- Classes are changed by single commands (`addMembers`, `removeMembers`, `renameClass`, `setClassArchived`), never by writing back a list that was read before, so a change stored by others (sync) stays (#114). `upsertClass` writes the exact list and is for new classes only. Classes are archived, never deleted by the teacher (#269); `DeleteClassUseCase` only takes back a creation. `SchoolClassRepository` serialises class writes with a `Mutex` so `deleteClass` returns what it deleted; `StudentDao.deleteStudent`/`restoreStudent` bypass it (accepted race).
- `BuiltInGradeScaleSeederImpl`, called by `GetAllGradeScalesUseCaseImpl` and after a removal of all data, creates the shipped scales from `GradeScaleGenerator` once per database (`areBuiltInGradeScalesCreated`), skipping stored ids so that a damaged scale is never overwritten. An empty list is therefore a normal state. If the state cannot be read, nothing is written and the next collection tries again.
- `ExampleRubricSeeder` (#350) runs inside it, only while that flag is unset and before the scales are written, so a stop in between repeats safely. It adds the bundled example unless a rubric is stored or data of the replaced app waits for its import, and never makes the scales fail. The scales it is given must be those of a new install, without retired ones. Accepted: if the scales cannot be stored and the teacher deletes the example before the next start, it comes back once.
- `HasOnlyUntouchedExampleUseCaseImpl` (#395) sees only rubrics that can be read; whoever asks compares the number in the tables too.
- `ImportExampleRubricUseCaseImpl` makes a new copy each time, on the scale the preview named; a scale that is gone is `ScaleMissing` and nothing is written.
- `GetLastSelectedGradeScaleIdUseCaseImpl` reads a saved id `"0"`..`"9"` of a version before #97 as `builtin-<n>` if only that one is stored; the preference itself is not rewritten.
- User-created and imported scales get random UUID ids, because rubrics keep the id of a deleted scale.
- `ImportSharedItemUseCaseImpl` (#129) reads the share again (a stopped one gives `NotRead(NotFound)`), plans with `SharedCopyPlanner` on the stored scales and their sources, and writes once through `SharedCopyRepository`. If the stored items cannot be read, nothing is written.
- `GetImportedItemsUseCaseImpl` is empty without `SharingAvailability`: screens take provenance only from it, so a release which hides sharing shows none.
- The accepted sharing rules (#298) are one preference for the device: a sign-out, a removal of all data and the deletion of an account leave it. Screens ask through the two use cases; only the sharing windows and the Import tab do.
- The settings of the calculations (#397, #398) belong to the device in the same way. `PreferencesRepository.getCalculationSettings` drops repeated values, because the store emits after every write of any preference. `GetResultRoundingUseCaseImpl` drops them again: a new chosen-grade option changes no text.
- Hidden items and blocked people (#298, `ModerationRepository`) belong to the device in the same way. A failed write is `None`.
- `DeleteGradeScaleUseCaseImpl` first copies the levels into affected `OnePerGrade` rubrics (`DeletedScaleLevels` in `:core:domain`, shared with the sync engine; it replaces an older copy). If a read times out or a copy cannot be written the scale stays, because nothing else can bring the grades back (#328). A missing or damaged scale has no levels to copy and is deleted.
- `RestoreDeletedScaleUseCaseImpl` and `CanRestoreDeletedScaleUseCaseImpl` read the same `DeletedScaleSources`, so the offer and the act agree. `DeletedScaleSourcesReader` adds the `RetiredGradeScales` to the shipped ones; nothing else may read them: the seeder would bring them back, and `OwnScalesCounter` would call them untouched. The scale is inserted, never overwritten, with a number behind a name that is taken.
- `EvaluationResultsBuilder` is the only path from stored grades to results, shared by the detail and progress use cases; it returns null when rubric or scale is missing or out of step.
- `GetEvaluationProgressUseCaseImpl` computes many evaluations with one grade query, on `DispatcherProvider.io`.
- `SetCriterionGradeUseCaseImpl` refuses a damaged grade. Student restore and rubric-edit moves write through the repository and copy stored values unchanged.
- `SaveEditedRubricUseCaseImpl` returns the grades the save pruned and re-inserts `restoreGrades` one by one.
- It does not undo changes stored by others while the editor was open (#114): `EditedRubricMerge` writes the editor's copy as it is while storage still holds `base`, else merges three ways (`RubricThreeWayMerge`). Known losses: text the editor typed on a criterion or level removed elsewhere is dropped; if the editor changed the criteria tree, its tree wins and a criterion added elsewhere goes with its grades; a change stored between the read and the write is overwritten (two transactions). `CombineWithStoredRubricUseCaseImpl` (#122) uses the same `EditedRubricMerge`, so what an editor shows is what its save stores.
- Name sorting for class screens is in `StudentClassIndex` (domain `NameOrder`).
- `GetEvaluationGradesUseCaseImpl` reads through the normal repositories, so an export shows what the app shows. It is not one snapshot, and each read is capped by `ReadCap`. `EvaluationGradesBuilder` leaves the result of an unfinished or unreadable student empty; who left the class stays while they have grades.
- A copied TSV gets a `'` before a text or grade which starts like a formula, HTML is escaped. In copied HTML the CSS padding left and right of a cell must not be above `cellpadding`, and no width is set: LibreOffice Writer would break words. A workbook needs no guard: only `<f>` elements run, and none is written. A new column with stored text is a `TableCell.Text`, never a `Number`.

### The workbook writer (`features/export/xlsx`, #319)
- `XlsxWorkbookWriter` writes one flat sheet itself, as no `.xlsx` library covers all four targets: seven parts in a ZIP with stored entries (`StoredZip`, `Crc32`), shared strings, no author, date or theme, so the same table gives the same bytes. Only common Kotlin, so R8 needs no keep rule.
- `CellNumber` decides what is a number. A grade only as `(0|[1-9][0-9]{0,8})([.,][0-9]{1,2})?`; a trailing zero gets a format which shows it. A threshold has its "≥ " in the number format, and a percent cell holds the fraction.
- `XmlText` keeps texts as typed: what XML cannot say becomes U+FFFD, "_xHHHH_" is escaped (spreadsheets decode it), a cell is cut at 32,767 characters. `SheetName` follows Excel's rules, which otherwise refuses the whole file.
- `CellStyle`s are collected from the cells into `cellXfs` (`StylesXml`); index 0 stays plain for cells the teacher fills later. Never number a style by hand.
- Tests read the files with Java's ZIP and XML code (`src/jvmTest`). `XlsxWorkbookWriterTest` also writes sample workbooks to `build/xlsx-samples/`: after a change to the format open them in LibreOffice (and Excel, if at hand) and look for a repair prompt. The only schema finding to accept is `xml:space` in the shared strings.

### Handing over anonymous shares (`usecases/sharing`, #138)
- Due while the stored owner of the data (`SyncFeed.owner()`, written with the answer about the data on this device, #116) is the signed-in account with a confirmed address. So nothing is given while that question is open or after "go back". No `SyncSetup` is asked.
- `HandOverStep` works inside `DeletionRecord.exclusively` and looks at deletion record, session, owner and marker again there: the server would accept items into a marked account, where nobody could remove them. 30 s at most, because sign-out waits for the same lock.
- Once per sign-in and process. After a failure or `Partly` again when a network is back or the app becomes visible, without a timer. It runs beside sign-in and sync and never holds them up.

### The sync word (`usecases/sync`, #121)
- `Synced` only while `SyncPhase.Synced` and no `SyncNotice.NotAccepted` is stored; if the notices cannot be read, nothing is said. Offline and every pause are `OnlyHere`; `Off` and `Syncing` are `Unsaid`.
- `SyncNotices` comes as `Lazy` and is touched only when sync is not `Off`: the rubric screens ask for the word in every build, and a build without accounts must not read the sync tables (`ReleaseSwitchTest`).

### Sign-out with a choice (`usecases/account`, #116)
- `SignOutOfDeviceUseCaseImpl` order: send (`syncNow`, at most 10 s and only while something is on its way); if the data is not that account's or a deletion is open, just sign out (`DataKept`, no question); ask the server (`SyncService.checkServerCopy`), then what would be lost here (`SignOutRemoval.localLoss`); sign out (`SignOutUseCase` inside `SyncService.withoutDeviceEntry`), then remove (`SignOutRemoval`). Signing out first, because it can fail and then nothing may be missing.
- **Never remove what may not be on the server without a yes to exactly that.** Rows that count as sent prove nothing when the account is gone, so the server is asked fresh: account deleted, or data gone or replaced, is refused whatever was accepted; "could not be asked" is a part of `SignOutLoss` like unsent changes and old data that was not imported. A new kind of loss goes in there and into `isWithin`. Known limit: an account deleted between that answer and the removal (the sign-out in between takes a few seconds at most) is not noticed.
- Removal destroys data, so whatever cannot be told keeps it: unknown account, unreadable or open deletion record, another owner, more lost than accepted, a failed write. A stop between sign-out and removal ends like "keep". Data has no owner until the take-over of a first sign-in (`:core:sync`) has committed, so a sign-out during its look or its question keeps it too.
- `ResumeDeletionUseCaseImpl` also calls `LocalDataDao.endSignOutRemoval`: nothing else repeats a failed removal of old copies.

### Deleting the account (`usecases/account`, #123)
- Order, never to change: marker, shared items, online data, account, this device. `AccountDeletionSteps` stores each stage only after the step before it was confirmed; a stage that is not stored ends the run before the next request. `Account` and later never go back to the server's data.
- `StopSharingStep` (#138) runs after the marker, so nothing is removed for a deletion that may not happen. It lists first and removes nothing if an item was not shown. The data and the login stay while a chosen item is left; leftovers (lines without an item) never stop the deletion. Last, whatever was chosen, it retires the account's sharer code (`retireSharer`, #298): without the login nobody could, so the data and the login stay until it is done. It uses `AccountShares`, never the anonymous session.
- `DeletionRecord` is the stored record with the one lock for everything that acts on it, sign-out included, and what holds the lock is not cancelled. It must stay a single instance. A record that cannot be read is never "no deletion".
- A marker that cannot be read, also not within the caller's `markerPatience`, is not "not marked": at `Online` `canCancel` is then null. Later stages of the record answer by themselves.
- Nothing is concluded from a missing user, whatever the stage (a revoked login looks the same). `Local` is stored only after `deleteAccount` was Right or by `ConfirmAccountGoneUseCaseImpl`, the teacher's own word, or on `LoginState.Gone` by `DeletedElsewhereQuestion`.
- **Account deleted on another device** (#121). `AskWhetherAccountIsGoneUseCaseImpl`: on `Gone` it stores the question first, then signs out (outside the lock, and only while the session is still that uid's). `DeletedElsewhereQuestion.store` asks again under the lock: data still of that uid, session still of that uid and not newly signed in, no record there. Otherwise nothing is stored and the answer is `Unclear`.
- `WatchAccountDeletedElsewhereUseCaseImpl` asks while sync is paused with `ACCOUNT_DELETED` or `SIGN_IN_EXPIRED`, at most once a minute. It emits for new questions only, not for one from an earlier start. A wrong question heals: a sign-in it sees complete takes it back without the server, and one that is found beside the question (start, opening of a window) once the server says `Exists`. `finishUnasked` never ends such a question; removing always needs `FinishLocalDeletion`.
- `SignOutUseCaseImpl` sets `AccountRequested` back to `Account` first. Another signed-in account drops a record, but never one at `Local`: that question is about this device.
- `RemovalClearUp` (shipped scales, selected scale) follows every removal of all data, also the one at a sign-out.
- The grade scales of `DeletionOverview` come from `OwnScalesCounter` (#379), not from `LocalDataDao`, which cannot know the shipped scales: every stored scale, damaged ones too, except the untouched shipped ones. "Untouched" is the rule of `BuiltInScales` in `:core:sync` (name, total points, grades): change both together. The scales get 3 s to answer, as the deletion window spins meanwhile; if they cannot be counted there is no overview, so no removal is offered.
- `LocalDeletionSteps`: `finishUnasked` (start job) ends "keep" and clears up after a committed removal; it never removes. `finish` is for a tap only and stores the answer first. The record is cleared last, so old copies that could not be removed (`LocalDataDao.endRemoval`) are tried again at each start; whether anything is still asked depends on `wasRemoved` alone. A retry forgets the selected scale only if it is not stored.
- A record with only that retry left (`isOnlyClearUpLeft` in `:core:domain`) counts as none for offers, new deletions, the notice and sync. Known gap: a later deletion on this device, of the same or another account, replaces it, so if that one ends with "keep" (or never gets to this device's part) the old copies stay for good. Nothing is lost.
- Tests: `DeletionDevice` is what survives a stop of the app, its `start()` a new process; `StopAndContinueTest` stops or fails at every write and request. A new step goes through `Interruption.step` there.

## Depends on / used by
- Depends on `:core:domain`, `:core:usecases:api`, Koin, Napier; its tests also on `:tools:fake-sync`. Used only by `:composeApp`.
- Needs from outside at runtime: DAOs, `GradeScaleApi`, `SharedCatalog`, `SharingAvailability`, `AccountService`, `AccountDeletionServer`, `AccountShares`, `AnonymousShares`, `SyncFeed`, `ConnectionReturns` (`:data:*`), `AppVisibility` (`:composeApp`), `GradeScaleGenerator` and `RetiredGradeScales` (`:core:ui`), `DispatcherProvider` (`:composeApp`).

## Verify
- `./gradlew :core:usecases:impl:jvmTest :core:usecases:impl:testAndroidHostTest` (tests and `Fake*` DAOs in `src/commonTest`).
- `./gradlew :composeApp:compileKotlinJvm` checks the Koin graph.
- `./gradlew :core:usecases:impl:pitestJvm` for mutation; `./gradlew :core:usecases:impl:ktlintCheck` (exits 0 even with violations).

## Gotchas and open work
- `UpdateGradeScaleUseCaseImpl` keeps the stored total points (an imported scale may not have 10) and ignores `defaultGradeName`.
- `GradeScaleRepositoryImpl` defaults its `scope` (no dispatcher); the harness di-koin doc forbids defaults on injected constructors.
- `TrackErrorUseCaseImpl` only logs (TODO: tracker service).
- `Mock*Dao` files in the tests are hand-written fakes, not a mocking library.
