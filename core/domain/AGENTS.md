# :core:domain — Domain models, grading math, data ports and server formats

## Purpose
Pure Kotlin heart of the app: grade scales, rubrics, classes and evaluations, the rules that compute grades from them,
the interfaces (DAOs, API, platform services) that outer modules implement, and how a synced row and a public share look on the server.

## Public surface
Sources are in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/`; the names below are its subpackages (`entities.*`, not `core.domain`).
- `models`: `GradeScale`, `Grade`, `PointedGrade`, export row/options; `models.weightedgrade`; `models.remote` (`GradeScaleDTO`, `RemoteError`).
- `models.rubric`: `Rubric`, `Criterion`, `LevelMode`, `CustomLevel`, `Descriptor`, `Evaluation`, `CriterionGrade`, `SchoolClass`, `Student`.
- `rubric`: `RubricCalculator`, `Levels`, `RubricDraft`, `LevelsDraft`, `CustomLevelEdits`, `DescriptorMapper`, `WeightMath`, `GradeShareCalculator`, `RubricThreeWayMerge`, `RubricMergeReport` (what of the other version a merge took and what it did not, for the notice), `RubricPart` (what a merge tells apart, stored in notices: never rename one), `DeletedScaleLevels`, `NameOrder`, `RosterOrder`, `StudentNameMatcher`, `StudentGradingStatus`, `RubricStructureValidator`.
- `sync`: server format of synced rows — `SyncItem`, `SyncCollectionType`, `RowKeyCodec`, `SyncRowEncoder`/`SyncRowDecoder` (`WireRow`, `ServerRow`), `ContentHash`, `SyncBatchEncoder` with `RowWrite` and `FrozenBody` (a batch read back), `DeviceEntryEncoder`; `SyncBase`, the content kept in `sync_row`; `SyncableStatus`, the states of a local change, whose names `:data:persistance:db` stores (never rename one); for the UI the port `SyncService` (`status`, `start`, `syncNow`; implemented in `:core:sync`; bound in `:composeApp`, where a build without sync gets one that does nothing) with `SyncStatus`, `SyncPhase` and `SyncPause`, the reasons why sync stands still.
- `sync.transport`: the port to the server, `SyncTransport` (`FrozenBatch`, `PushOutcome`, `ServerMeta`, `PullPage`, `DoorbellSignal`), with what every implementation shares: `syncToken`, `PullPager`, `ServerAnswers`. Implemented in `:data:network` and `:tools:fake-sync`; called by `:core:sync`. `SyncServer` makes one transport for each account and device (implemented in `:data:network`). Beside it `AccountDeletionServer` (#123), the marker and the delete of the online data, with `DeletionMarking` and `AccountService.syncRequest` for every implementation; same two implementers; called by the deletion use cases in `:core:usecases:impl`.
- `sync.store`: the port to the database for the engine in `:core:sync`: `SyncStore.transaction` gives a `SyncTransaction` with `LocalRows`, `LocalRowWriter`, `LocalChanges`, `KnownRows`, `Outbox`, `ParkedRows` (`ParkedRow`), `SetAsideGrades` (`SetAsideGrade`), `NoticeBook` (`NewNotice`), `StoredRelations`, `SyncStateRecord` and `savepoint`. `RowNames` is what a teacher calls a row, for every notice. Implemented in `:data:persistance:db`. Beside it `SyncFeed` (`SyncOwner`, `SyncQueue`), which wakes the worker; implemented there too.
- `sync.notice` (#119): `SyncNotices`, the list "What sync changed" for the screens of #121 and #122, with `SyncNotice`. Implemented in `:data:persistance:db`; nothing asks for it yet. The engine writes all kinds but `NotAccepted`, which is read from the refused changes, through `NoticeBook`.
- `sync.device`: what the sync worker asks the platform: `ConnectionReturns` (a hint that a network is back; implemented in `:data:network`), `AppVisibility` and `BackgroundTime` (implemented in `:composeApp`). Only the sync engine and its host in `:composeApp` ask for them. Beside them how a device appears in its account (#119): `DeviceDescription`, what this device says about itself, and `AccountDevice` with its `DeviceKind`, what is read back (also in notices).
- `release`: `AccountFeatures`, the release switch for accounts, sync and sharing (#225, root `AGENTS.md`).
- `sharing`: public copies of grade scales and rubrics — the port `SharedCatalog` (implemented in `:data:network`), its models (`ShareId`, `NewShare`, `SharedContent`, `SharedItem`, `SharedEntry`, `OwnShare`, `ReportReason`, `ReportReceipt`, `SharingError`), `SharingAvailability` (whether this build offers sharing: the release switch is on and it knows a server; screens show nothing about sharing without), `SearchKey`, and the server format (`SharedRequests`, `SharedAnswers`). `:feature:sharing` publishes, lists and stops the own shares and reports through it (#130, #131); search and import are `:feature:importer` (#128, #129).
- `sharing`, import (#129): `SharedCopyPlanner` turns a `SharedItem` into a `SharedCopy` (written through `daos.SharedCopyDao`), `SharedScaleMatch` says which own scale a shared one is (`reusableScale` for a rubric's import, `identicalScale` for "you already have this"), `ImportedItem` / `ShareOrigin` say where a copy came from.
- `daos`: persistence ports (`GradeScaleDao`, `RubricDao`, `EvaluationDao`, `CriterionGradeDao`, `SchoolClassDao`, `StudentDao`, `SignedInAccountDao`, ...). For deleting the account (#123): `AccountDeletionDao`, the stored record, and `LocalDataDao`, which counts, leaves or removes what is on this device.
- `models.account`: `Account`, `AccountSession`, `AccountError`, `AccountIdToken`; `ProviderSignInError`, how a Google sign-in can end (apart from `AccountError`, which sync and sharing match exhaustively). For deleting the account (#123): `SignInProof`, `ConfirmSignInError`, and `DeleteAccountError`, whose cases say whether the account may be gone; `PendingAccountDeletion` with its `AccountDeletionStage` (what this device still has to do; the names are stored, never rename one), `LocalDataOverview` and `LocalDataResult`.
- `network`: `GradeScaleApi`, auth, account (`AccountService`), analytics, diagnostics ports. `AccountService.deleteAccount` deletes only the login: the online data has to go first. Only `DeleteAccountUseCase` calls it and `confirmSignIn` (#123); no screen does yet.
- `features.export`: `TableClipboardExporter`; for "Export my data" (#134) `DataExportJson` over a `DataSnapshot` of `ExportTable`s (read through `daos.DataExportDao`) and `ExportFile`. There is no port for saving a file yet.
- `de.felixlf.gradingscale2.utils` (beside `entities/`): `fractionToPercentText`, `gradedPercentText`, `PercentRounding`, shared by the screens and the CSV export.
- `util`: `DispatcherProvider`, `GradeScaleGenerator`, `stringWithDecimals`, `toLocaleDoubleOrNull`, `MockGradeScalesGenerator` (previews/tests).
- `BuildConfigs` (generated by `build.gradle.kts`: package name, version code, organization).

## How it works
- All percentages and weights are `0.0..1.0` fractions; percent text comes from the formatters in `utils` (screens and CSV export), never from a second one. Constructors `require(...)` the invariants: scale `totalPoints > 0`, sibling weights sum to 1 within `WeightMath.EPSILON`, criteria at most 2 levels deep.
- Only leaf criteria (`Criterion.leaves()`) carry grades and descriptors.
- A stored `exactPercent` outside `0.0..1.0` (NaN, ±∞) does not fail construction: `CriterionGrade.isDamaged` marks it and the value is kept as stored. The leaf then has no value (never the midpoint), `damagedCount` counts it and `StudentGradingStatus.Unreadable` goes before every other status.
- `RubricCalculator`: a leaf value is `exactPercent`, else the level midpoint. A main subtotal stays null until all its leaves are graded; the final value is normalised over graded weight only (provisional). Results are computed, never stored.
- `GradeScale.gradeByPercentageOrNull` compares `gradedPercentage(x)` (adds `1e-9`) with the thresholds, so float underflow (`8.1 / 10`) does not drop a grade. Callers pass the raw fraction; do not add the epsilon again. It returns the lowest grade below all thresholds, null only for an empty scale.
- `Levels`: `OnePerGrade` levels are keyed by grade uuid, thresholds rounded to whole percents. `Custom` levels are best first and end 0.01 below the one above; validation returns typed errors, it does not throw. More than 7 grades defaults to custom.
- Descriptors are keyed by (criterion, level key). On a scale or level change `DescriptorMapper` moves texts by level midpoint and joins rather than drops; `ScaleChangeOutcome` tells the UI what happened.
- `RubricThreeWayMerge` (sync, architecture §7.3 in the design repo) combines two edits of one rubric against the last synced version: per part, the criteria tree whole, each descriptor on its own; a part changed on both sides keeps local, which is the later sync. A side that removed a criterion or level makes no claim about its texts, so they survive if the other side's structure wins (also a losing switch to a scale whose levels are unknown). The editor's save calls it (`SaveEditedRubricUseCase`, #114), and so does the engine for a pulled rubric with an unsent change (`:core:sync`, #112). `RubricMergeReport` judges the same parts, and the same cells (`DescriptorThreeWayMerge.keptCells`): change them together.
- `Rubric.deletedScaleLevels` keeps the level order of a deleted scale. `DeletedScaleLevels.keepIn` fills it, for the app's deletion and for one that arrives by sync; without it `DescriptorGatherer` puts the texts in the best level.
- DAO ports: reads are `Flow`, writes return `Option` (None = refused or failed). Damaged stored items are left out of reads; `GradeScaleDao.getStoredGradeScaleIds` still names them. `areBuiltInGradeScalesCreated` / `createBuiltInGradeScales` create the shipped scales once per database, with fixed ids (#97). KDoc on `SchoolClassDao`, `StudentDao`, `EvaluationDao` defines roster sync and undo; implementations must follow it. A stored class is changed by the `SchoolClassDao` commands (add, remove, rename, archive), never by writing back a member list that was read before (#114). The teacher archives classes and never deletes them (#269); `deleteClass` is the Undo of a creation.
- `@Serializable` `PersistentList` fields use `PersistentListSerializer` (WasmJS).
- The data export JSON names its layout (`format`, `version`); tables and keys are the stored table and column names. Change the layout only with a new `version`.

## Imported copies
- A copy has only new ids (rubric, criteria, custom levels, scale, grades); descriptors follow. Level keys of a one-per-grade rubric map by the index in `sortedGrades`.
- An own scale is used instead of a copy only if total points and the best-first (name, percentage) list are equal, so a reused scale never grades differently from the preview. Preference: copy of the same share, same name, built-in id. An edited copy is not used again. A shared grade scale alone is always copied.
- For the sync engine's first-sign-in dedupe (not written yet): equal `source_share_id` does not mean duplicate. "Import again" makes two on purpose, and copies get edited, so a first-sign-in dedupe must also require equal content and must not merge two copies of one side.

## Sync rows
- Design: `sync/sync-engine-architecture.md` §5.1 and §6 (gradingscale2design). The `@SerialName`s, key encoding and golden files (`src/jvmTest/resources/sync/v1/`) are the server format: once a release syncs, do not change them. A field added after the first release that syncs needs a default; a change to the rubric body raises the `rubrics` schema.
- Variants follow the tables, not the models, and check nothing themselves: the encoder and decoder return typed problems, never throw, and problems carry no row text (pupil names).
- A row key has at most 600 bytes (`RowKeyCodec`): the server's limit of 768 is for the whole path. `EncodeProblem` names are stored as the reason of a `FAILED` change: never rename one.
- Every field is written, also `null`s. Unknown fields are ignored. `ServerRow` keeps the envelope when the content is unreadable.
- A pulled row keeps its JSON (`source`, on `ServerRow` and `UnreadableRow`), so that it can be kept whole and read again by `SyncRowDecoder` after an update. It holds pupil names: `ServerRow.toString()` leaves it out, `UnreadableRow` is not a data class.
- The server refuses what its rules do not know (`firebase/database.rules.json`, whose tests send these golden files through them): texts over 1,000 characters, a rubric body over 1,000,000, a new collection or envelope field. A new optional field in the content passes while it is a number, a boolean or a text of at most 1,000.
- A rubric is one row; its body is a JSON string in canonical form (leaf descriptors, sorted), with `sortKey` and `sourceShareId` beside it. `ContentHash` hashes content, not text, so it is equal on all platforms.

## Sync store
- One `transaction` is all or nothing; `None` = nothing was written. A broken rule (another batch, capture off, a lost state row) throws inside and ends as `None`, so callers never catch in the block.
- `savepoint` is the part that can fail alone: one server row with its content, `KnownRow`, entries and parked copy. `None` = this row was refused and undone. A broken rule and a cancellation still end the whole transaction, so a bug never looks like a refused row.
- `LocalRowWriter` writes and deletes rows as the server has them, without the rules of the DAOs. Invariant: after `write(item)`, `LocalRows.read` gives the same `ContentHash`, or the row would be sent back for ever.
- Every `Outbox` call names its batch, because a late answer may belong to one that another worker has replaced.
- `LocalRows.gradeScale` gives a whole scale, whose grades are the levels a rubric merge has to know; None if it is not stored or damaged.
- `LocalRow.Damaged` is not `Gone`: a gone row becomes a tombstone on the server.
- A parked server row is held: never pushed. `ParkedRow.source` is the whole row as the server sent it, because `heldTombstoneKeys` reads its `deletedAt`. For all reasons but an applied `NEWER_SCHEMA` its `KnownRow` stays as it was. Children of a held tombstone wait too. `ParkReason.IN_USE` is a row that waits for the last page of its pull (a tombstone, a rubric that takes grades along, a grade without its criterion); its stored name is older than that meaning. The tombstone of an unsent grade can wait longer, until its rubric can be read.
- `LocalRowWriter.isInUse` says which row must outlive its tombstone (a class with evaluations, a roster row with grades). `StoredRelations` answers questions over several tables (`rosterDifferences`: where a roster does not follow its class); it only reads, and `:core:sync` decides.
- `SetAsideGrades` are local grades whose criterion went away through sync, with the names of that time. They are no server rows: `ParkedRows` does not see them, nothing sends them. `LocalRowWriter.gradesLostBy(rubric)` names them before the rubric is written.
- `NoticeBook.put` belongs in the savepoint of the row that caused it. A notice says what happened to which thing; how much was lost is counted when it is read, so a pull that runs twice counts once. `SyncNotice` holds names of pupils: no data classes, and a report about a refused change contains its `code` and collection only.
- `SyncBase` keeps the content of rubrics (merge base) and classes (their tombstone carries it), null for all others. The same rule applies to content that was sent (`SyncBase.of(collection, content)`), so a confirmed row has the base a pulled one gets.
- `SyncFeed`: both flows emit the present state at once and never end. `newestEntry` may rise only when a row is marked as changed, by the teacher or with `LocalChanges.mark` by the engine. If it rose when the engine freezes, confirms or releases entries, sync would wake itself for ever. It may fall: the reader remembers the highest.

## Sync transport
- A batch is one `PATCH` under `/users/{uid}`: rows, the ack of this device and `meta/lastWrite` together, so that the ack proves the rows (§4.2). A burn writes the ack alone, without `epoch` while the account has none.
- A token comes only from `AccountService` through `syncToken(uid)`: another account's is `OtherAccount` and nothing is sent. Transports never retry or refresh on their own (the doorbell alone asks for a fresh token after a refusal). `Refused` speaks for one request only: an earlier copy of the batch may have landed.
- `AccountDeletionServer`: the marker is the point of no return, so call `deleteData` and the delete of the account only after `mark` was Right. A Left of `mark` never means "nothing happened". Unlike a transport it renews a refused token once by itself (`syncRequest`). A marker which cannot be written is looked up first and the token renewed only if that read is refused too: a marker of another device is no reason to renew.
- `SyncTransport.writeOwnDevice` replaces the entry of this device in `meta/devices`, in a `PATCH` of its own without `meta/lastWrite`, so it wakes nobody. Nothing calls it yet (#119). `DeviceDescription` makes the name fit for the rules (at most 100 UTF-16 units), so what is seen is what is sent.
- `ServerMeta.devices` comes with every `meta`, so reading names costs no request. Only an entry makes a device; an ack only makes its `lastSeen` later, and stays when the entry is deleted. An entry that cannot be read is left out and never makes `meta` a `BadAnswer`: one from a newer app would stop all other devices.
- A device can be named after its owner: `toString()` of these types leaves the name out. The `wireName` of a `DeviceKind` is on the server: never change one.
- All rows of one batch share `updatedAt`, so `PullPager` asks again with twice the limit while a full page holds one time. It judges the raw rows, before decoding: also `PullPage.newestUpdatedAt` (for the cursor) and `UnreadableRow.rev` (null without a whole number).
- Errors and outcomes carry no texts from the server or an exception: their messages can quote the URL with the token. Types which hold rows are not data classes.

## Deleting the account (#123)
- Nothing counts as "the account is deleted" without proof: `deleteAccount` was Right, or the teacher said so. A missing user never proves it, because a revoked login looks the same.
- `AccountDeletionDao.isDeletionPending()`: while true nothing may sync, whatever the uid and stage of the record. An emptied account looks like one whose data was all deleted. The sync worker follows it (`SyncPermit` in `:core:sync`): it stops when a record is stored and goes on when it is cleared, so a record that nobody finishes keeps sync off.
- `LocalDataDao.removeAll` cannot be undone: only a tap of the teacher, with counts read just before, may lead to it. Its KDoc says what the mark of a removal is for.

## Shares
- Design: `sync/sharing.md` §2-§4. The payload is one JSON string with the `@SerialName`s of `ScalePayload` / `RubricPayload`; golden files in `src/jvmTest/resources/sharing/v1/`. Shares are never rewritten: a change which an older app would read wrongly raises `SharedType.payloadVersion`. `RubricPayload` holds the synced `RubricBody`, so a change to that body does too.
- A payload comes from anyone: `SharedContentValidator` checks it the same way before sending and after reading; bad content is `Unreadable`, never a throw. It is public so that the share form refuses at opening what `publish` would refuse.
- `publish` refuses listed words (`BlockedWords`, English, German, Spanish; whole words, accents kept) in every text which becomes public (`SharedTexts`), as `SharingError.BlockedWord`: the one error with a text, the teacher's own word. A new public text field goes into `SharedTexts`. Reading does not filter.
- The server compares the search entry and the owner's list with the item, so a field without a value is not sent. Its limits (`SharePreparation`) come from the rules.
- `SearchKey` has its own, longer fold table than `NameOrder`; entries compute their keys when read, so the table can grow.

## Depends on / used by
- Depends on no project module; coroutines, Arrow, immutable collections, kotlinx.serialization (`api`: sync codecs expose `JsonElement`).
- Used by all other `:core:*` modules, every `:feature:*:impl`, the `:data:*` modules (except `wasmjs-storage`) and `:composeApp`.

## Verify
- `./gradlew :core:domain:jvmTest :core:domain:testAndroidHostTest` (tests in `src/commonTest`; golden sync files in `src/jvmTest`).
- `./gradlew :core:domain:ktlintCheck` (exits 0 even with violations: read the output).
- Mutation: `./gradlew :core:domain:pitestJvm` (defaults to `entities.rubric.*`; override `-Ppitest.targetClasses` / `-Ppitest.targetTests`).

## Gotchas and open work
- `PointedGrade.nameOfScale` returns the scale id, not its name. No code reads it today.
- KDoc on `LevelsDraft` says `:feature:rubric:api` references it (#18); no `:feature:*:api` depends on this module.
- `DiagnosticsProvider` has a TODO to integrate logging.
- KDoc cites "spec §x" and "OQ-n"; that spec is not in this repo.
