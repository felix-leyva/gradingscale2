# :core:sync — the sync engine

## Purpose
Decides what a device sends to the server and what it does with rows from there. Pure Kotlin over ports of `:core:domain`; it knows no SQL and no HTTP. It covers sending (#110), taking rows over (#111), downloading a restored account completely and recognising an old copy of the data (#117), merging a rubric that both sides changed (#112), the repairs of what spans several rows (#113), the worker that decides when (#115) and the first sign-in that gives the data its owner (#116). `:composeApp` puts the sync service and the first sign-in together and starts them, only with the release switch on.

## Public surface
Package `de.felixlf.gradingscale2.sync`.
- `RowChange.between(LocalRow, KnownRow?)` — the one answer to "does this row differ from the server?".
- `SyncRound` (`run`, `sendOnly`), `RoundResult`, made by `syncRound(...)` for one account and device: what the worker calls, and nothing else.
- `syncService(SyncParts, scope)` — the `SyncService` of the app, called only by `SyncModule` of `:composeApp`, behind the release switch. `SyncParts` has no defaults: a new part is a compile error in the app.
- `syncSetup(SyncParts, GradeScaleGenerator, PreferencesDao, scope)` (`sync.setup`) — the `SyncSetup` of the app, called there too.
- `PushChanges` (`resolve`, `push`), `PushResult`, made by `pushChanges(...)` for one account and device.
- `PullChanges`, `PullProblem` — contract of a pull; `pullChanges(...)` builds it. `PushChanges` (after a refusal) and `SyncRound` call it.
- `ParkedRowReport` — for diagnostics: collection and reason of a row that could not be taken over, nothing else.
- `pullChanges` and `syncRound` also take the `RubricArrivalReport` of `:core:domain`, see "Rubric arrivals".

Package `sync.setup`: `syncSetup(SyncParts, GradeScaleGenerator, PreferencesDao, scope)` — the `SyncSetup` of `:core:domain`, see "First sign-in". All else there is `internal`.

## How it works
- Design: `sync/sync-engine-architecture.md` §4-§8 (gradingscale2design).
- The ports are `SyncTransport` (server) and `SyncStore` (database, `entities.sync.store`), both in `:core:domain`, because `:data:*` may depend only on that.
- Everything that must hold together is one `SyncStore.transaction`. Never call the network or change the dispatcher inside it.
- A marked row need not have changed: only `RowChange` tells. Dirty (§7.1) = `changes.unsent(key) != null` **and** `RowChange` is `Upsert` or `Delete`.
- A damaged local row is neither sent nor a deletion; the server's copy may repair it.
- While a batch is in flight nothing is applied: the transaction that applies checks `outbox.batch() == null` itself.
- **"Is it still the same account?" is `SyncState.isOfEpoch`, never a comparison of `epoch`** (#117): `PullChangesImpl`, `BatchFreezer`, `OwnStore.reasonOfEpoch` and `ServerCopyCheck` ask it. During a full download `epoch` is null and `resync` set; taken for a new account, the device would create epoch 1 in an emptied one. `BatchFreezer` freezes nothing while `resync` is set, `ServerCopyCheck` says `Unknown` then, and `FirstSyncWatch` does not end by a refused row. Whether it was **restored** is `SyncState.isBehind`: only a higher epoch. See "A restored account".
- `minReadSchema` is checked by the caller, before it calls `PullChanges`: `SyncRound` does.

### A round (#115)
- `SyncRound.run`: drop unchanged rows (offline too, so that the number of waiting changes is right), settle an open batch, `meta` and the gates, the state of the account (`ResyncStart`), pull, push. It stops at the first step that is not done, so nothing is pulled in a pause or beside an open batch. An idle round is four small requests, and once an hour a fifth: see "Devices of the account". The push reads `meta` and the gates again, but only if it has something to send. A round that ends as `FullResyncNeeded` runs **once** more from the start, because the epoch may have changed in its middle: a restore, or another new device that sent first. So each round of an account that stays in that state asks its few questions twice.
- `sendOnly` is the push alone: no pull unless a row is refused, and no request without changes. It never begins or goes on with a complete download, and never makes a new device of an old copy: it sends nothing there and leaves all as it is.
- `TryLater` of the push also covers "no connection". After it, and only then, the round asks `config()` once more to tell `Unreachable` from `TryLater`: "offline" would be untrue while the server refuses rows.
- An account that is being deleted can still be read, so an idle device notices it only when a change is refused or the data is gone. A device that never downloaded anything (no epoch) and has nothing to send does not notice it even then: a server without an epoch looks like a new account, and the round ends `Done`. The first sign-in (#116) has to ask for the marker itself.
- **A deleted account is never `FullResyncNeeded`.** `/users/{uid}` is gone then and `accountState/{uid}` stays, so the server has no epoch while the device knows one. Before a call ends as `FullResyncNeeded` (and before `ResyncStart` forgets anything), `ServerReader.unlessDeleted` asks for the marker first: `Paused(ACCOUNT_DELETED)` if it is there, the mapping of the error if it cannot be read. `PushRun.push`, `ResyncStart` and the pull of `SyncRoundImpl` go through it, and `resolve` can end so only after `RefusalCheck` has asked; `PullChanges` itself only says `EpochChanged`, so a new caller has to ask too.
- Pure rules: `AckVerdict` (what the ack of this device says), `AccountStateRule` (go on, download everything again, nothing to download, old copy, or stop), `waitAfter` (the longest wait after a result; wake-ups, also a ring, only shorten it) and `syncPhaseOf` (the `SyncPhase` for the UI). What the last round found stays while the next one runs, so an idle round stays `Synced` and nothing flickers (#121). `Done` with waiting rows is `Syncing`, also while they wait for a refused one: the screens of #119 and #121 must not promise that it ends by itself.
- `SyncService.activity` (#121) is what moves with every round: `ActivityRecord` holds it, `ReportingRound` tells it of each `run` that ended `Done` (never `sendOnly`; the worker's progress cannot, as an equal result changes nothing there). The time comes from the injected `Clock`, is kept while the sign-in is expired and forgotten for another account or `Off`.

### A restored account (#117)
The owner's script (`firebase/review/RESTORE.md`) puts an account back to a backup and raises every `rev` and the epoch. A device then ends with the restored data **plus what it had not sent**.

| Known epoch | Server | |
|---|---|---|
| any | an ack ahead of this database | an old copy: see "An old copy of the data" |
| none, but a complete download has begun (an old copy that never synced) | none | nothing to download, so no page would ever end it: marker asked, then `OLD_COPY` entries settled and `endResync` in one transaction; the push makes epoch 1 as for a new account |
| none | any | go on: a new account or a first download |
| E, also during a complete download that began with E | E | go on |
| E | higher | `ResyncStart`: download everything again |
| E | lower or none | the marker, else `FullResyncNeeded`. Nothing changes here and nothing is sent; only a restore with an epoch above the known one ends it (`--min-epoch`), not a sign-out |

- **Begin** (`ResyncStart`, one transaction, never beside a batch, the marker asked before): `forgetRevisions` (`rev` 0; base, hash and `isDeleted` stay, or an unsent deletion would be no change any more), all server rows in `sync_parked` go (grades that were set aside stay), cursor 0, `resync`. The decision is made again in the transaction, because another worker may have ended the download meanwhile.
- **Pages** are those of any pull, and nothing is sent before the last one. The merge table holds: `rev` 0 makes every row news, and the base is still the last common state. An interrupted download goes on from the cursor. `PullBasis` also compares the device id and `resync`: a new download changes neither epoch nor cursor if none of its pages has come yet.
- **Last page** (`ResyncEnd`, in its transaction; epoch and marker asked before it): rows that the account has not, not even as deleted, are deleted like rows with a tombstone. **This is the only place where a missing row deletes anything.** All of this must hold: known from the server and alive, still `rev` 0, not parked, not due in this page, stored exactly as the server had it (not by its entry: a difference without one is an unrecorded change), no `OLD_COPY` entry (such a row is sent again if the account does not have it), and at least one row came. **An empty tree deletes nothing, at no point of the download.** What counts is that this page has rows, never that the cursor is above 0. `rev` 0 alone never says "missing": the row may be parked.
- **The account loses all rows during the download** (between two pages or two rounds, epoch as before, no marker): the last page is empty although the cursor is above 0. It is not applied; `PullChangesImpl.beginAgain` sets everything back to the start (`downloadFromStart`) and the round looks once more. From cursor 0 the account is empty and all goes up again, also what the first pages brought: as known rows they would be refused on their `rev`. No endless loop, because an empty answer at cursor 0 ends the download.
- Then `settle`, before the repairs: what is still at `rev` 0 is forgotten, and a stored row that nobody knows any more is marked, so that it is sent. That is an unsent change, a row whose deletion SQLite refused, one that something here needs, or everything if the account was empty. A `FAILED` change is marked again if its row was forgotten just now, or a refused rename would keep a class and all below it from an emptied account. A missing row is never parked, because no server row would come and free it.
- **Made again** (`madeAgainKeys`): deleted, sent, and made again here without sending that. The restore raises the old tombstone, which is no news, so the row stays and is sent on the new `rev`. It is no deletion for `DeletedElsewhere` either, or the grades of a scale that was made again would wait for it for ever. If its parent goes in the same pull, it goes along. A row known as alive is deleted as always, with a notice if it had an unsent change.
- Known limits: an account that is emptied **in part** during a download, or emptied and then filled by another device, looks like one that never had those rows. Clean rows that had not come yet go here, without a notice; those that had come stay here and are not sent again, as after any row removed by hand. So an admin never removes single rows: a tombstone, or the restore script. A server that has a living row without its parent (the script makes none) loses the row here, if the parent is missing. An evaluation parked as `MISSING_PARENT` whose old rubric here is missing goes with that rubric, as with an ordinary tombstone of the rubric. Deletions that sync itself has marked and not sent (a grade that was set aside, a repair) are sent after the restore like those of the teacher. A pull that hung in a request while the restore ran and then got a page of it still under the old epoch takes a raised tombstone for news: a row made again offline goes then, with a notice. A "one per grade" rubric has no levels if its scale is deleted and nobody can leave it a copy: if the backup was made between the deletion of the scale and the copy, or if all devices deleted the scale offline while the restore put the rubric back on it. The teacher chooses another scale.

### An old copy of the data (#117)
A database that was copied to another device, or put back from a backup, has changes that the original may have sent long ago. It becomes a **new device** that downloads everything; a sent change of the original must never come back as news.

**Two checks**
- **At the start** (`OldCopyCheck`, called by `SyncServiceImpl` before it follows the permit): `sync_state.installation_id` differs from `InstallationId`, which is stored outside the database. No request, no sign-in needed: a copied folder usually arrives signed out, and an edit made before the sign-in counts as new. The owner is read in the transaction that resets. `None` (locked Keychain, disk error) is **never** "missing": nothing syncs, the usual waits, the status stays `Off`, one error in the log. A database with an owner but without an id counts as a copy.
- **By the ack** (`AckVerdict`, the only place that reads one), because the id can have been copied too, or two copies run at once:

| Ack of this device | Verdict |
|---|---|
| none, or below the open batch | `OPEN`: the batch can still land |
| the number of the batch, naming it | `ARRIVED` |
| the number of the batch, naming its burn | `SPENT`: released |
| the number of the batch, naming anything else or nothing | `OLD_COPY`: another copy used the number. **Never release here** |
| above the batch; without a batch at or above `next_seq` | `OLD_COPY` |

- Whoever finds `OLD_COPY` only answers `PushResult.OldCopy(ack)`. `SyncRoundImpl.run` alone acts on it (`OldCopyReset`), and only if `AckVerdict.isStillOldCopy` says so again **in the transaction**: another worker on this database can have sent the next batch between the read of the batch and that of the ack. The round ends as `TryLater`; the new device id ends the worker, and the service starts one for the new id. The old id stays on the server, it may be the original's.
- **The reset** (`beginOldCopy`, one transaction): `setAsOldCopy` (one `OLD_COPY` entry per row, the batch goes), then a new device id, `next_seq` 1, cursor 0, `resync`. `sync_row` keeps its `rev`s: they say what an old change was based on.

**What happens to an old change** (an `OLD_COPY` entry), row by row in the complete download:

| Server | Old change |
|---|---|
| still the `rev` it was based on, or never had the row | kept: `PENDING` after the last page, sent once by the new device |
| exactly what this device had sent last (`OldCopyEntry.isVersionSent`: `rev` **and** content) | kept, without a rubric merge: it was made on top of that |
| any other version, also a deletion | dropped, the server's stands. No notice (owner's decision): nearly always the original had sent it |
| a version that this app cannot take over (parked) | stays `OLD_COPY`, nothing sent, until a pull applies that version. As `PENDING` the old value would win then |
| a newer schema that could be taken over | the server's stands and the row is held as always; the old value is gone |
| an account that was restored too | dropped if the server has the row, because every `rev` was raised; else kept |

- An edit made **after** the reset stands beside it as `PENDING` and is a normal change. A rubric is then merged on `OldCopyEntry.base`, the content of the moment of the reset, or its old changes would count as today's. That base is good for one merge: the entry goes in the savepoint of the merge.
- **A save without a change is no edit.** Some DAOs write a row again as it was, and the triggers mark it. So `LocalVersion` ignores an entry whose content is still that of the reset (`OldCopyEntry.hash`), and `DeletedElsewhere` drops it when its row goes, or it would be sent as a deletion. A new reader of `changes.unsent` during a pull asks `LocalVersion`.
- **A row that is deleted after the reset is a deletion, also if no `sync_row` knows the row** (`OldCopyEntry.isGoneSince` with a `PENDING` entry): it can have landed without an answer, or the original has sent it. So `UnchangedRows` leaves such an entry until the download has ended, and a version of the server does not bring the row back. The same holds for what a change of the teacher takes along, such as the grades of a removed criterion.
- `OldCopyEntries.settle` runs on the last page of every pull, after the rows and before `ResyncEnd.settle` and the repairs, since `ServerOrphans` stops at rows without a reason. An `OLD_COPY` entry of a row that is gone since is dropped: a `PENDING` one beside it says that the teacher deleted the row, else it went with its parent and `ServerOrphans` decides.
- `UnsentBelow` leaves `OLD_COPY` out: an old change that goes with a parent makes no notice either.
- Known limits. A copy with a copied installation id is found only if the ack moved on: a data folder put back on the same computer from before a later take-over is not. If original and copy share the id and the copy syncs first, the **original** becomes the new device, and an unsent change of it is dropped if the copy changed that row on the server. Edits between the app start and the end of the first check, or while the id cannot be read, count as old. An old deletion with an unchanged `rev` is sent like any deletion, with what is below it now. If an old deletion of a parent loses against a newer version of the parent, the old deletions of its children whose `rev`s did not change are still sent.

### Devices of the account (#119)
- `DeviceEntryKeeper` runs after a `run` that ended `Done`, never after `sendOnly`: it stores the devices of the `meta` this round has read (`KnownDevices`, no request) and writes the entry of this device if it is due.
- **At most one entry per hour, account and process**, whatever the server has or answers (`OwnEntryRule`): what counts is the last try, and a failed one uses up its hour. Never compare with the entry on the server: one that never fits would be written in every round. `OwnDeviceEntry` remembers the tries, so there is one per process and not one per worker.
- **Nothing about it may change the result of a round**, not even a part that throws or lets a timeout out: everything there is in `attempt`. Only the cancellation of the round passes.
- A sign-out goes through `SyncService.withoutDeviceEntry` (`OwnEntryWithdrawal`): the entry is removed (3 s, failure ignored) and `OwnDeviceEntry` is held until the sign-out has ended, or the running worker could write it back. It waits 3 s for a write that is on its way, and removes nothing if that takes longer. The hour of the account starts anew, so a later sign-in writes the entry at once. **A new writer of the entry goes through `OwnDeviceEntry.writeIfDue`.**
- `SyncService.checkServerCopy` (`ServerCopyCheck`) is for whoever deletes data here because it is on the server: marker and epoch, asked now, 5 s for all requests. Never use the status for that: `Synced` is as old as the last round, and a missing epoch shows as `Syncing`. A first sync that has not ended is `Unknown`. It compares epochs like the engine, so an account that was emptied without a mark and filled again by a device with the same first epoch is not noticed.
- An entry rings no doorbell. So another device learns a new name with its next round, up to 10 min later, and this one sees its own a round after it was written. Until then a notice says "another device".

### The worker (#115)
- `SyncServiceImpl` follows `SyncPermit` (open deletion + owner in the database + session): `Off`, `Blocked` with a reason, or one `SyncWorker` for the account, which has ended before the next one begins. While the address is not confirmed, "app visible" and "Sync now" call `AccountService.reload()`.
- **While `AccountDeletionDao.isDeletionPending(localData)` nothing runs** (#123), whoever is signed in and also if reading the record or the mark of the removal fails. A record that only repeats the clear-up after a committed removal is not pending, or a later account could never sync here. While it is pending the permit is `Off`, so a running round or last send is cancelled and the doorbell closed. What the round had begun is safe: its transactions are whole, and the marker on the server refuses a late batch. `leaveAccount` and `removeAll` may run beside a round that is just ending, because `OwnStore` finds another uid then and writes nothing. If the deletion is cancelled, the next round settles the open batch. `SyncByItselfTest` deletes the account at every moment of a round. A damaged preferences file is not a failed read: the store erases it and the record is lost; then only the server's marker pauses sync (`ACCOUNT_DELETED`).
- `SyncWorker` has two parts: the last send when the app is hidden, and `RoundLoop` (round, wait, round) while it is awake. On a phone it is awake until the last send is over, then the doorbell closes too; elsewhere always.
- `RoundLoop` puts every signal into one channel and decides in one coroutine. `RoundTiming` holds the decision and has no coroutine in it: change the rules there, with `StreamWatch` and `LocalChangeWatch`.

| Signal | After `Done` | After a failure | In a pause |
|---|---|---|---|
| "Sync now", network back, visible again | at once | at once, waits begin small again | at once |
| Ring on a connected stream | at once | 30 s after the last round at the latest, the failure count goes on | – |
| First ring of a connection | – (30 s until a round has proven the stream) | the same 30 s | – |
| Local change | 1.5 s after the last, 10 s after the first at the latest | – | – |

- A signal during a round is kept and gives one more round.
- A local change is a `SyncQueue.newestEntry` above the highest seen. A `changes.mark` of the engine looks the same (`BlameStore`, the merge of a `FAILED` rubric, `recorded { }` in a pull): it costs one more round after `Done`. **A repair of a pull must not mark rows again in every round**: sync would never rest. `ApplyTwiceTest` checks it.
- Hidden, on every platform: 500 ms for what screens still save, then a running round, then `sendOnly()`, once more if something was recorded meanwhile; 25 s for all of it. Its result is ignored on purpose. Visible again cancels it, and the round that starts settles what it left open.
- `SerialRounds` is the only caller of `SyncRound`: two calls at once would end as `TryLater`.
- Nothing that throws may end sync: `attempt` makes a round a `TryLater`, and `SyncServiceImpl` starts the worker again with the same waits. It logs the class name only, never the exception: messages can quote rows. It lets a cancellation pass only if its own coroutine is cancelled; a stray one (a timeout let out by a part) is a failure. A flow of a part goes through `withoutStrayCancellation`, or such a timeout would end its collector without a trace; a new flow needs it too, and a call of a part outside of a round needs `attempt` (`BackgroundTime.during`, `AccountService.reload`).

### A pull (§6.5, §7)
- `PullChangesImpl` fetches pages of 2,000 rows; `PageApplier` makes each one transaction. In it: `PullBasis.problemIn` (uid, device id, epoch, cursor and `resync` still as when it was asked for, no batch), capture off, parked rows and page together, upserts parents first, tombstones children first (but rubrics before members and classes: a rubric takes its evaluations along, which would keep the class; and scales before their grades, which are the levels to copy), cursor, capture as before. The last page of a complete download first says what is missing (`ResyncEnd`). Every last page then settles the entries of an old copy (`OldCopyEntries`), after them a complete download is settled (`ResyncEnd.settle`), and then it repairs, in this order: `WaitingRows`, `RosterRepair`, `ServerOrphans`, grades that were set aside for pupils or evaluations that are gone are removed, and in a savepoint of its own `NoticeBook.settle` (see "Notices"). A new repair belongs into this order.
- **A pull has no upper limit.** Rows come in the order of `updatedAt`, so one that is written again meanwhile moves to a later page. Never stop at `lastWrite`: such a row would be in no page, and "not here" would not mean "does not exist". The last page is the one without `nextSince`; the cursor can be newer than the `lastWrite` read before.
- **Deletions wait for the last page.** On a page before it the tombstone of a stored row is parked as `IN_USE`, that of a row that is not stored is applied at once. So upserts go before tombstones across pages, and members, grades and children go in one transaction with their parent, wherever their tombstones were. After an interruption the waiting rows are held, and the last page of the next pull applies them, also without news.
- **So does a rubric that takes grades along**: if it would remove a criterion with stored grades (line 1 or merged), it is parked as `IN_USE` before the last page. A later page can bring the criterion back, or the tombstones that tell which grades the other device deleted itself. A grade whose criterion is missing waits as `IN_USE` too on these pages, because it may belong to that rubric.
- **The epoch is checked again before the last page** is applied, by a first download and by every pull of more than one page: if the account was deleted or restored between two pages, the last one can be empty, and waiting tombstones and repairs would run on a part of the server. A device that knows the epoch pulls a single page without this request, unless the page is empty although the device had rows from the server: then it cannot be told from a deleted account. If the epoch changed, the pages before stay. A first download stores the epoch in the transaction of its last page, so after a change its next call goes on from the cursor; a device that knows another epoch fetches nothing until `ResyncStart` has begun a complete download.
- `RowApplier` gives each row one savepoint for content, `sync_row`, entries and its parked copy. Parking comes after it.
- Line 0 is `KnownRevisionRule`, the other lines `RemoteRowRule`:

| # | Local | Server | Action | Entry in `syncable` |
|---|---|---|---|---|
| 0 | any | known `rev` | skip, unless the row is parked and was not taken over | – |
| 1 | clean | upsert | write | dropped if there is one without a change |
| 2 | clean | tombstone | delete with children, or bring back: see "Deleted, but still used" | unsent children `DISCARDED` |
| 3 | unsent, stored | upsert | keep the local change; a rubric is merged | see "Line 3" |
| 4 | unsent, stored | tombstone | as line 2 | it and unsent children `DISCARDED` |
| 5 | unsent, deleted | upsert | stay deleted | stays, so the tombstone is sent |
| 6 | unsent, deleted | tombstone | nothing | dropped |

- After every line but 0 `sync_row` describes the server's row, also for 3 and 5: the next push builds on that `rev`. The rule goes before the question for parents, or a deletion made here would be parked and never sent.
- `DISCARDED` has the server key of the thing that explains the loss in `last_error`: see "Notices".
- Children that go with their parent keep their `sync_row` alive with the old `rev`, as the server has them. `ServerOrphans` finds them by it.
- A tombstone is applied without readable content, but not if `c` does not fit its key. A rubric and a class keep their content in `sync_row` (`Tombstone.asKnown`): that of the tombstone, which is the server's last living version, else what this device had synced. A damaged one is not sent, or the server would refuse the deletion. `WaitingRows` brings a class back from it that was deleted here.

### Line 3 (`UnsentRowKeeper`, §7.3)
- Same content on both sides: nothing is merged or written, the entry is dropped. Else a rubric becomes the result of `RubricRowMerge` (`RubricThreeWayMerge` for the parts, the same rule for `sortKey` and `sourceShareId`); every other row stays as it is here. Contents are compared by `ContentHash`, never by `equals`.
- Entry: dropped if the result is the server's row; untouched, `FAILED` too, if it is the local row; else `PENDING`, also if it was `FAILED`, because the content is new. Capture is on for that one mark only.
- `sync_row` gets the **server's** row, never the merged one: it is the base of the next merge, also of a second pull before the push.
- No usable base (`sync_row` missing, known as deleted, body damaged, or a living row without a body because `BatchConfirmer` could not read the stored batch body) or a result with ids that a save would refuse: local is kept whole and sent. A missing base comes back with the next pull of a newer server row or the next confirmed push.
- SQLite refuses the merged rubric: parked as `REFUSED`, nothing changed, and it is held, so later edits of this rubric wait with it. It is freed when the cause goes, when a newer server version can be merged, or when the local edit wins the refused part. Never "keep local" instead: that would send it over the other device's work.
- Levels come from the stored scales, and the page has applied its scales and grades before its rubrics. A scale that is not stored only means that no text is dropped. Known limit: one grade deleted from a scale that stays leaves its text in the rubric.

### Grades that lose their criterion (`LostGrades`)
- Lines 1 and 3 write through `ContentWriter`. Before a rubric is written it asks `rowWriter.gradesLostBy` for the stored grades on criteria that are gone or no longer leaves (from the tables, so a damaged rubric counts too) and settles them in the same savepoint. Afterwards nobody would find them, and the next push would send tombstones without a word to the teacher.

| Grade here | Set aside | Its entry in `syncable` |
|---|---|---|
| its evaluation or pupil is deleted in the same pull | no | `DISCARDED` if unsent, else none, as for any child of a deleted row |
| unsent, `FAILED` too | yes | a tombstone if the server has the row, else none |
| clean, with a tombstone in this pull | no: the other device knew it | none |
| clean, with a newer version in this pull or parked as `UNDECODABLE` | no: that version waits, `WaitingRows` decides about it | none |
| clean, nothing about it | yes: the other device did not know it | a tombstone, or it would stay on the server for ever |

- "In this pull" are all due rows of the last page, the parked ones included. Known limit: if the tombstones come only with a later pull (a deletion of more than 500 rows), grades that the teacher deleted on purpose are listed too. And a clean grade is listed only on the device that notices it first.
- `SetAsideGrades` keeps the grade with its names and the written descriptor of its level (`LostGradeNames`, from the rubric before the write), one per cell; the server's row of the same cell can be parked beside it. They are never sent, never put back and in no result; the notice of their rubric lists them for #122. All entries of a page go through one `GradeShelf`: the first grade of a cell wins, so the unsent one of this device is not replaced by the server's; an entry of an earlier pull is. Its names are those of the rubric before the write, else of the stored one, else of the last version of the server; what nobody can read stays null.
- The teacher's own removal of a criterion goes through the DAO and deletes the grades as always. If a newer version of such a grade arrives before the deletion is sent, the deletion stays (line 5), but the value is listed: nobody here has seen it.
- **A screen that gives an evaluation another rubric, or takes a criterion away, must not leave grades behind**: a later pull would list them as lost.
- `recorded { }` is the one way to mark a row during a pull: capture on for that block only. Never mark before the content or the known state is found to differ, because a new entry wakes the worker of #115.

### Deleted, but still used (`TombstoneApplier`, last page)
| Tombstone of | Stays if (`NeededRows`) |
|---|---|
| a class | it has an evaluation, after those deleted in the same pull have gone |
| a member | its class stays although it was deleted, in the same pull or in an earlier one while its return is not confirmed yet, and the pupil is not deleted in the same pull |
| a roster row | it has a grade, and neither pupil nor evaluation is deleted in the same pull: taking a pupil out of a class never deletes grades |

- The row that stays is known as deleted with the `rev` of the tombstone and is marked. So `RowChange` sends it with the next `rev`, an unsent rename goes along, a `FAILED` entry becomes `PENDING`, and the tombstone that comes again in the overlap is skipped (line 0).
- `ClassReturn` completes the members of a class that stays, in the savepoint of the class: pupils on the rosters of its evaluations who have not left are added at the end, in list order. Not one whose membership is parked. It also sends the unchanged members again: a third device that has pulled the deletion lost them with the class and would not get them otherwise. And if a class comes back from the server while its deletion here is unsent, the unsent deletions of its members end too.
- **The tombstone of an unsent grade waits** (`IN_USE`) while a version of its rubric is parked that this device could not take over: the criterion may be gone in it, and then the grade is set aside with that version instead of ending as a notice. Not if its pupil or evaluation is deleted in the same pull.
- A class deleted **here** whose evaluation arrives comes back at the end of the pull: see `WaitingRows`.
- A class that only an evaluation in `sync_parked` needs waits as `IN_USE` with its members: see "No tombstone because of a refused write". A roster row does not wait for a parked grade: the grade writes it again, at the end of the list.
- `RosterRepair` marks a roster row that stays as left in the same pull, if the pupil is no member any more. So a class that is deleted by a later pull and comes back does not get the pupil again.
- `ScaleLevelsKeeper`: a deleted scale goes, and leaves a copy of its levels in every "one per grade" rubric without one (`DeletedScaleLevels`, the rule of the app's own deletion). A copy that is there is never replaced: it comes from the device that deleted the scale. A damaged scale or rubric does not stop the deletion. If SQLite refuses a copy, the scale waits as `REFUSED` and its grades with it (`IN_USE`). A scale restored on one device (#328) is an ordinary new row with the old id: it comes back on the others, and its device drops the copies.
- Mark repaired rows only through `recordChanged`, after content and `sync_row` are written: it compares first, so a pull without a repair writes no entry.
- **Known limit, to change before the accounts release** (#407: the owner decided that the rubric comes back like a class): today it does not. The app deletes only a rubric without evaluations, but cannot know one that another device has made with it and that has not arrived here. That evaluation and its grades then go everywhere: with a notice on its device if they were unsent, without any if they had been sent. `TwoDevicesTest` pins this.
- Known limits: a parked evaluation keeps the members of its class also if this app cannot read it, but only by its `p2`; one without that keeps nobody. The grades of a scale that were deleted by an earlier pull than the scale leave no levels to copy. A class whose members were deleted by an earlier pull comes back without them: its rosters have followed (graded pupils as left, the others gone). A member who went here with a class in an earlier pull and has no tombstone is not brought back either, if an evaluation then brings the class back here and names that pupil on no roster. The server rules prevent that state: they take no evaluation of a deleted class, so the device that has it brings the class back itself and sends all members again. When a rubric merge keeps a criterion that the other side removed, that side's tombstones still delete the grades on it. An evaluation uploaded in several batches while its class is deleted elsewhere can lose ungraded pupils from its roster. A repair tombstone that is not sent yet still goes out if another device brings the parent back meanwhile; the next pull of that device can then miss a member. Grades can go the same way: if the deletion of a pupil or an evaluation is undone on the other device, the grades below it that the deleting device never knew were marked here in the same pull as the deletion, and their tombstones still go out. A pupil whom a teacher took out of a class on purpose is a member again if the device that keeps the class gets this removal together with the deletion of the class, or before the return of the class is confirmed: it cannot tell the two reasons for the tombstone apart.

### Rubric arrivals (#122)
For a screen that has a rubric open: which rubrics a page has changed, and by which device (`RubricArrival`). A plain update makes no notice, so this is all that tells it.
- `RubricArrivalWatch`, one per page, keeps what was stored before each write of a rubric and compares it with what is stored at the end of the page. So a write that was undone, one of the same content (the own echo) and a merge that keeps all of this device report nothing. Place in the list and source do not count. A rubric that was not stored before, or is gone at the end, is left out.
- **Who writes a rubric during a pull calls `beforeWrite` first**: `ContentWriter` (lines 1 and 3, waiting rows too) and `ScaleLevelsKeeper`.
- Reported after the commit of the page, never from inside the transaction. The next pull knows the rows and would report nothing, so `PageApplier` runs the transaction and the report under `NonCancellable` and throws a cancellation of the pull afterwards. It starts no page in a pull that is cancelled already.
- The report does not suspend. An exception it throws is logged by class name and ignored, so that no listener fails a pull; a `CancellationException` or a fatal error is not caught (`Either.catch`).
- A complete download (#117) brings every rubric again and reports only those it changes. A rubric that is removed as missing or sent again is not one of them. One that keeps the levels of a missing scale is, with `restore` as its device: no name belongs to it.
- The first sign-in writes rows itself (`CombineStepWriter`), not through a pull, and reports none.

### Notices (#119)
What sync did by itself and the teacher has to know goes into `transaction.notices`, in the savepoint of the row that caused it: a refused row leaves none. A notice wakes nobody, because it touches neither `syncable` nor the wire. `device_id` is the `by` of a server row (`RemoteContent.by`). A rubric without an unsent change is told too: "levels gone" when another device puts it on another scale and graded levels go by it, "scale gone" when another device deletes its scale.

| Notice | Written by | Device |
|---|---|---|
| deleted elsewhere | `DeletedElsewhere`, called by `TombstoneApplier.delete` and `LostGrades`: the only place that writes `DISCARDED` | that of the tombstone of the subject |
| grades set aside, one per rubric | `GradeShelf.put`, the only place that calls `SetAsideGrades.put` | that of the rubric, or of the grade that found no criterion |
| class is back | `ClassReturn.tell`, from `TombstoneApplier.bringBack` (deleted there) and `WaitingRows.bringBack` (deleted here) | the one that deleted the class, or that wrote the first evaluation |
| rubric combined | `UnsentRowKeeper`, after the merged rubric is written, also if the result is the local one: so a rubric that waits or is refused leaves none | that of the server's row; none if two merges before the OK came from different devices |
| levels gone, one per rubric (#310) | `LostLevels`, from `ContentWriter` (a rubric write of line 1 or 3 takes level keys away) and from `TombstoneApplier` (another device deleted a grade of the scale) | that of the rubric, or of the tombstone; none if two removals before the OK came from different devices and levels of both are still gone |
| scale gone, one per rubric (#321) | `LostLevels.tellScaleDeleted`, from `TombstoneApplier` after another device deleted a scale that was stored here | that of the tombstone of the scale |

- **Every put of a set-aside grade puts the notice of its rubric again**, or no screen lists the grade; the new id makes an OK or a deletion for the old list harmless.
- Only lost work makes a notice: an unsent change (or a damaged row with an entry) that a deletion took. A clean row just goes. Unsent roster rows are bookkeeping of the app: their entry is dropped and never counted.
- The subject is what the teacher knows (`LostSubject`): the first of rubric, evaluation, pupil, class and scale that has a tombstone in the same pull, else the row that took the change along. `last_error` of each lost change is that subject, and by it they are counted. Names are read before the delete.
- `RubricMergeReport` (`:core:domain`) says which parts came from the other device and which lost against this one. No notice if both are empty: the same content, only the place in the list, the source or the draft flag differs, or the other device only wrote texts in a criterion or level that this one removed. A second merge before the OK adds its parts (`NoticeBook`). A merge that sets grades aside leaves two notices about the same rubric; #122 joins them by the subject.
- **Levels gone** names the removed level keys (`RubricLevelKeys`: custom level ids, or grade ids of the stored scale, else of the copy of a deleted one), not a number of grades: `:data:persistance:db` counts when the notice is read, so later pages can still bring or change grades. `LostLevels` puts it for every removal, graded or not. So the last page settles: keys the rubric has again are dropped, and the notice goes if the rubric is gone or no grade lacks a level. A notice nobody sees would else tell a later change made here as another device's. A grade that the teacher deleted here makes none (`SETTLE`).
- **Scale gone** is put for every readable rubric on the scale, with or without evaluations, because one may come with the same pages; whether it is listed is asked when it is read, and the last page settles (`NoticeBook.settle`). Only for a scale stored here before the delete, also a damaged one: a first download gets tombstones of scales it never had. The teacher's own deletion makes none. A rubric that the same pull moves to another scale is not on it any more, because upserts come first. A `LevelsGone` of the rubric is hidden meanwhile (no level can be told), and a "deleted elsewhere" about an unsent edit of the scale stands beside it.
- `ClassReturn.tell` skips the notice if a name is missing. A notice must never throw for that: it would undo the repair in whose savepoint it is written.
- Known limits: if the tombstone of a parent comes only with a later pull, the lost changes name themselves. If SQLite refuses the deletion of the parent, the notice about its children is true only after the next pull. A device that deleted a class gets no notice if the other one has already sent the class again. A class that a third device deleted in an earlier pull and that an evaluation brings back counts as deleted here, because `sync_row` does not know who deleted it. A member that `ClassReturn` only sent again, or added itself (`completeMembers`), counts as a lost change if the pupil is deleted before the member is confirmed. A text that the other device wrote or edited in a criterion or level that this one removed is dropped on purpose and not told, also not by a notice about other parts of that rubric.
- Known limits of "scale gone": the deleting device is not told when other devices' evaluations on that scale arrive. A device that never stored the scale is not told, in any pull, nor is one that gets a rubric naming an already deleted scale in a later pull, or whose rubric is parked then. A rubric without evaluations is told only if one appears while the row lives. OK removes the only reminder in the list. The settle runs only on the last page, so a scale that comes back on an earlier page of an interrupted pull and is then deleted here is still told as the other device's.
- Known limits of "levels gone": a scale deleted as a whole tells no lost level (grading cannot be opened then, so "choose them again" would be false; "scale gone" tells it). Grades that arrive after the OK, or after the pull that removed their level, are not told. The device that changed the scale itself gets no notice when another device's grades on the old keys arrive there, because no pull removes a key; the device that graded pulls the rubric and is told. A key that is removed, added again and removed here with no completed pull in between is still told as the other device's.

### Rows that still wait (`WaitingRows`, last page)
- Only rows parked as `MISSING_PARENT`. `WaitingRowReader` reads the situation, `WaitingRowRule` decides, the first line that fits counts:

| Situation | Action |
|---|---|
| in doubt: newer schema, stored here in another version, a living version of a missing parent parked (of a grade: of any parent), its rubric parked, or a member whose missing class is wanted (below) | wait |
| a parent (not the class of an evaluation, not the roster row of a grade) is not stored and known as deleted | deleted on the server |
| evaluation, only its class is missing, content of the class known | the class comes back, with the evaluation and the rosters that name its members |
| grade on a criterion that neither side has (the rubric is readable and has no unsent change) | set aside, deleted on the server |
| grade, only its roster row is missing | roster row written again, then the grade |
| everything is there | taken over |
| else | wait |

- Classes come back first, or their members would count as children of a deleted class; then parents first, so that a chain ends in one pull.
- Each repair has a savepoint. One that SQLite refuses is undone alone, and the next pull finds it again without a mark. That holds for its children too: all that hangs on a parent whose return was refused waits with it. **What the pass remembers has to be undone with it** (`WaitingRows.parked`): a living parent that is missing there turns its children into orphans, and their tombstones delete them on every device.

### No tombstone because of a refused write
A tombstone, sent or applied, must never rest on a parent that is missing only because a write was refused, or because a row before it is late. The evidence is what waits in `sync_parked`, never a list in memory, so it also holds in later pulls:
- A living parked version of a parent: its children wait (`WaitingRowReader`, `ServerOrphans`), also if this app cannot read that version.
- **Wanted classes** (`wantedClasses`): those of living evaluations in `sync_parked`, read from `p1` and `p2` so that an unreadable one counts too, unless the rubric of the evaluation is dead. The evaluation brings the class back later, but only its rosters name pupils, so a member who is on none would be lost. `WaitingRowReader` and `ServerOrphans` leave the members alone, and `TombstoneApplier` lets the tombstones of the class and its members wait (`NeededRows.mayBeNeeded`).
- A new place that marks or applies a deletion asks both questions. `RefusedWriteTest` fails every write once and checks it: give a new case a scenario there.

### Rosters (`RosterRepair`, last page)
- The roster of an evaluation is its class and the graded pupils who left it. `StoredRelations.rosterDifferences` finds the pairs that break this, `RosterRule` (pure, with the table) decides: add, rejoin, mark as left, remove. After `WaitingRows`, because classes, members and grades have to be settled; before `ServerOrphans`, which must not see a row that is about to be written.
- A pupil marked as left stays without grades too: the app keeps the row while the last grade is cleared and hides it.
- **Rosters must not swing between two devices** (`RosterDoubts`). Nothing is done for a pair whose membership or roster row is `FAILED`, because the other devices never see that change and would undo the repair; nor for one with a parked membership, roster row or living grade, nor below a parent whose tombstone waits. A roster row that the server has as deleted comes back only when the membership has arrived there.
- Two devices can add the same pupil at different places: the later sync wins, and no screen shows the place of a roster row. Members with the same `position` are ordered by id.

### Children that only the server has (`ServerOrphans`, last page)
- Known as alive, not stored here, no entry, and a parent named in its key is not stored either: it went here with its parent, so its tombstone is marked. Nobody else would send one.
- Never on doubt: not a held row, not a row whose missing parent can still come back (a living version of it is parked, or it is a wanted class), and not a member of a class deleted in the same pull, because a third device may bring that class back in the same minute. Those are found by the next pull, if the class stays deleted.
- **If a scale, rubric, class or pupil is missing without a reason, it marks nothing** and logs an error without ids: then the bookkeeping is broken, and every row would look like an orphan. So whoever removes rows with capture off removes their `sync_row` too, and removing the data of a device or changing the account (#116) empties `sync_row`, `sync_parked` and `syncable` in the transaction of the data.

### Parking (`RowParking`)
| Reason | Tried again |
|---|---|
| `MISSING_PARENT` (a missing criterion too), `REFUSED` | with every page |
| `IN_USE` | on the last page of every pull |
| `UNDECODABLE` | by another `appVersion` |
| `NEWER_SCHEMA` | `rev` in `sync_row`: taken over, again when the app knows that `s`. Higher: refused, with every pull |

- Of a pulled and a parked version the higher `rev` counts, the pulled one if nobody can compare. A row without a readable `rev` is never skipped.
- A tombstone at the known `rev` never runs again: the teacher may have made the row again since. An applied one of a newer schema stays parked until the app knows that `s`, because the server refuses a row with a lower `s` than the one it has, and with it the whole batch. Then only the entry is removed (for a class its content goes to `sync_row` once more) and the new row can be sent.
- A child whose parent is not stored here is parked, never dropped, also if the parent is known as deleted: it can come back on the next page. `WaitingRows` decides about it after the last page. While the tombstone of a stored parent still waits, the child is stored like any other and goes with the parent on the last page; its `sync_row` stays alive, so `ServerOrphans` finds it.
- `IN_USE` is a row that waits for the last page: a tombstone, a rubric that takes grades along, or a grade without its criterion. After a complete pull three kinds can be left: the grades of a deleted scale, while SQLite refuses to delete the scale, the tombstone of an unsent grade whose rubric is parked, and the tombstones of a wanted class and its members. It is no fault and never reported. One that failed before (`REFUSED`, `NEWER_SCHEMA`) keeps that reason while it waits, or it would be reported with every pull.
- `PullChanges` must not call the push, which holds its lock meanwhile.

## Sending
- `PushRun` is one call: settle the batch in flight, drop pending rows that would send nothing (`UnchangedRows`, also offline), then `SendLoop`: freeze (`BatchFreezer`), send (`BatchSender`) and confirm (`BatchConfirmer`) until nothing can be sent. `ServerReader` is what the call reads; its one forced token refresh is per call. No waiting or retrying inside: `TryLater` leaves that to #115.
- Only the ack proves arrival, and only `AckVerdict` reads it (table in "An old copy of the data"): confirm, release after the own burn, resend the same bytes, or stop as an old copy. A batch found at the start of a call is always treated as unknown, so app start needs no step of its own.
- `OwnStore` wraps every transaction: another uid or device id in `sync_state` ends the call as `StateMismatch` and writes nothing. Do not use `SyncStore` directly here.
- Two workers on one database are kept apart by the batch id in each `Outbox` call; the `Mutex` covers one instance only.
- `BatchBuilder` + `PendingRowReader`: upserts parent-first up to 500 rows or 1 MB, tombstones child-first only after all upserts. A row whose parent is not alive on the server or in the batch waits, without an error; so do held rows and children of a held tombstone, and a grade whose rubric has an unsent change that is not in the batch, if the server's version does not have the criterion yet (`GradePlaces`): another device would have to set it aside. A clean rubric never holds a grade back. A row that can never be sent is `FAILED` with an `EncodeProblem` name or `DAMAGED`: codes only, never text of the row.
- Confirming takes rev, hash and base from the frozen body and writes `sync_*` tables only, so no screen reloads. The epoch is stored only by the batch that created it.
- A stored batch whose body is damaged is never sent: its ack confirms it from the frozen entries (without a base), else it is given up.

## Refused batches
The server never says why, so the engine finds out (§4.3).
- `RefusalCheck` rules out everything but the batch: it landed, the token was old (the same batch goes again), sign-in, address or a deleted account (nothing can be written, the batch stays), a gate or another epoch.
- `BatchGiveUp` takes a batch back: a burn spends its number, and only an ack that names this burn unfreezes the rows. The ack then names the burn (`burn-<batch id>`), no longer the last batch that arrived. Never release a batch without that: a late copy could still land.
- The first refusal of a call blames nothing: pull, then the same size again. After that `Bisection` halves until one row is refused alone. That row is accused if a pull changed nothing about it, and then rows go one by one until one is accepted. Pull and check run only at the first refusal and for a single row.
- An accused row need not be bad: wrong rules refuse good rows too. `Blame` judges per `RowGroup` (collection + upsert or deletion). `FAILED` needs an accepted row of the group in the same call, or that at most two rows of it were refused in all. Three without an accepted one close the group for the call; they stay `PENDING`, go to the end of the queue, and the result is `TryLater`. Ten accused rows end the call.
- Codes in `last_error`, never rename one: `REFUSED_UPSERT` / `REFUSED_DELETE` are provisional and tried once more (five per call) when a row of the group is accepted; `REFUSED` is final, and only an edit sends the row again.
- `BlameStore` compares row and rev again in the transaction that settles, because an edit of a `PENDING` row leaves no trace.
- A `TryLater` can mean three or more bad rows, which cost a few refused batches in every call. So the worker backs off up to 5 min, and no entry wakes it after a failure. Moving and retrying rows uses `changes.mark`, which needs capture on and makes a new entry.

## First sign-in (`sync.setup`, #116)
Gives the data of a device its owner, which starts sync. Plan and reasons: `plans/gradingscale2/issue-116-first-sign-in` in the harness repository.

- `SyncSetupImpl` follows deletion record, owner and session, as `SyncServiceImpl` does, and never calls it: the take-over commits the owner, and that starts sync. Each change of those three is a new `SetupEpisode`, which ends what ran for the one before, also a question. `SetupSituation.of` says what an episode does.
- One attempt (`SetupRun`): look (`AccountLook`), shipped scales, deletion record read again, then `AccountTakeOver` in `NonCancellable`, because its own commit cancels the episode.
- `AccountLook` reads the whole account into memory and writes nothing anywhere: marker, config, `meta`, all pages, `meta` (same epoch), marker again. A part is no answer. The marker is its first request, so `ServerReader.isAccountDeleting` renews a refused token as `meta` does.
- `AccountTakeOver` is **one** `SyncStore.transaction`, whole or nothing: deletion record and session checked at its start and before its end; `TakeOverRule`; `forgetAccount` (always, so nothing of another account stays); `removeAll` or the combine plan, with capture off; built-in scales (marked as created if the account has rows, else created); `adopt` with a new device id and the installation id; `markAll`. `SetupRun` reads the installation id before; `None` is `TryLater` and writes nothing, because with an id that is not stored the next start would take the data for an old copy. A refused row rolls all back.
- `TakeOverRule` (pure) holds consent: an answer is only good for what was shown. Combine asks again if a count grew on a side, "use account data" also if the account's fell or it has nothing of the teacher's, "replace" if more would be lost or other accounts are meant. The questions carry the uids for this; a changed consent rule belongs there, with a case in `StaleQuestionTest`.
- The same commit makes the hand-over of shares due (`HandOverSharesUseCase`, #138), which compares owner and session: the owner must never be stored before the teacher's answer.
- What the answer "replace" or "use account data" removes is not imported from the old app again (`LocalData.removeAll`); the copies of the old files stay.
- Data of another account: asked without any request about the new one. Unchanged rows are dropped first (`OtherData`), so that only real changes count as unsent. After an answer which could not reach the server, it is asked again only once the server answers (`AccountLook.canReach`): otherwise "Try again" offline would offer the same answer (#345).
- Setting up ends in `FirstSyncWatch`: it sets `first_sync_done` once the epoch is known (or, in a new account whose rows were all refused so that no batch made one, once a row is `FAILED`), no batch is in flight and `BatchBuilder` finds nothing to send (the take-over itself if neither side has a row). Not "no pending entry": what waits for a refused row, such as the roster of a refused pupil, stays `PENDING` without an error. What can still be sent holds it back, offline too, and so do rows that the engine tries again: rows it refuses without judging them bad (`TryLater`, see "Refused batches"), so with such a general fault it does not end. It asks the builder again after every write that can change the answer (`SyncFeed.sendWrites`, not `queue`: a parked row changes no count), also after a restart.
- Progress (`FirstSyncTally`, collected only while setting up): per `SyncGroup`, done = rows the server is known to have alive without a waiting change, which never goes back and never passes the total. The take-over leaves a `FirstSyncOutline` in memory (direction, and the rows of both sides per group), recorded before its commit, because the new owner is followed at once. After a restart there is none: the direction is `Combine`, and a total is done plus waiting once the epoch is stored, unknown before. A refused row never counts as done, nor does one that waits for it, so the end is the state `Done`, not a full bar.
- Waits and wake-ups are those of a sync round (`SetupWaits`); an open question waits for nothing but its answer. What throws is `TryLater`.

The pure rules:
- `SetupSituation.of` and `needsAnswer` — whether to look at the account and whether to ask the teacher. A record of a deletion that cannot be read counts as pending, and is read again every 30 s (`watchDeletionPending`, for the service too).
- `OwnData` — whether a side has work of a teacher (`isIn`) and how much (`countsOf`, `DataCounts` of `:core:domain`). A row of the account that cannot be read counts as data. `lastSeenDevice` names the other device. `OwnScalesCounter` of `:core:usecases:impl` uses the same "untouched" rule as `BuiltInScales` for the removal warnings (#379): change both together.
- `CombinePlanner.plan(LocalContent, AccountContent, builtInScales, newId)` — what to do to the rows **here** so that the engine's merge table does the rest: `CombineStep.Write`, then `Remove`, then `Know` (`sync_row`), in the order given.

### What must stay true
These rules can destroy a teacher's data. `CombinePlannerPropertyTest` checks them over generated pairs of sides, and `PlanRun` what a caller could not write.

- No rubric, scale, class, pupil, evaluation, grade value or text of this device disappears. An equal one of the account may stand in its place (rules 10 and 11, only equal content, never two of one side into one). Two exceptions: built-in scales nobody touched **and no rubric here uses** (damaged ones count), whose version and deletion the account decides, and stale grades (criterion no leaf of the evaluation's rubric).
- A built-in scale that a rubric here uses is the teacher's own, untouched or not: another version would change results without a word. If the account's differs, it is copied like any other scale.
- **A scale that a rubric uses, here or on the account, keeps exactly its grades.** One extra, one less or another percentage changes results. So any difference makes a copy, also under a header that cannot be read (its grades are compared both ways), and also a grade left behind below a scale the account deleted.
- **Two questions, two views of `AccountContent`.** "Does the account differ?" is asked of `appliedItem`, which includes rows of a newer schema: the engine writes what it can decode of them, and what stays here under such a key overwrites them after an app update. `Know`, rule 5 and the pairs of rules 10 and 11 use only `item`, which this app reads completely. Only a malformed row (`isMalformed`) cannot be compared.
- An unused untouched one never stays where part of the account's cannot be read: every stored row is marked, so what stays would be written over the account's changed grades. So rows that cannot be read do lead to steps: this removal, and copies of a scale or an evaluation that would be written over them (also of an evaluation whose rubric moved, or a rubric whose scale moved, if the account's cannot be decoded).
- Whatever differs from the account under the same key moves away under new ids, with everything that points at it: a scale with its rubrics and their level keys, a rubric with its evaluations and grades, an evaluation with roster and grades. The old rows are removed **without** `Know`, or `ServerOrphans` and the next push would delete them in the account.
- `Know` as alive only for a row that is stored afterwards with the same content. The exception is rule 5 (a built-in scale changed here, untouched in the account, and used by no rubric there; with a rubric there that may be hidden, `mayHideRubrics`, it is a copy instead): it records the account's whole scale, so that the differences are sent, and a grade removed here is deleted there by `ServerOrphans`, which works because every stored row is marked and this one is not stored. `Know` as deleted for every stored row the account has deleted, so that the next push brings it back.
- `LocalContent.storedRubrics` must name **every** stored rubric with its leaf criteria from the tables, damaged ones too: a rubric that is missing makes its grades look stale. The constructor refuses that.
- A damaged rubric, or one `RubricStructureValidator` refuses, is never rewritten, and its scale never removed or moved (`pinnedScaleIds`; if the account's differs, a copy is added beside the account's version, also under a header of a newer schema; the exceptions are in the limits).
- While any grade row of the account cannot be read, no scale is paired with one under another key: none is known to be complete. A row whose key cannot be named does not count for this.
- A new ID that a row refers to (a new collection, a new reference) has to be followed by the moves (`ScaleMove`, `RubricMove`), and a new collection has to be counted in `OwnData`.

Known limits:
- A malformed row under a key that is here too is taken to be equal, because nobody can compare it: scale header (its grades are compared), grade, cell, rubric, evaluation. The value here wins once an app can read the row. A malformed grade that only the account has joins the scale then, and evaluations of the account on a malformed rubric follow the rubric here until then.
- A scale that a damaged rubric uses, and whose header on the account is malformed, deleted or missing, stays under its key with all rubrics on it: living grades of the account below it join it, and those here are written over the account's.
- Only a damaged rubric is no row of `LocalContent`. Every other row with impossible values is one and moves like a sound one. An evaluation without its class, which no database with foreign keys has, cannot be written under another key: if its rubric moves, the take-over fails as `TryLater` and nothing changes.
- Classes, pupils, members and roster rows have no copies: the version here wins, whether the account's can be read or not. The loss is a name, a flag or an order. So does the name of an evaluation, and the place in a list.
- Rows whose key cannot be named are compared with nothing; they only make `mayHideRubrics` true.

## Depends on / used by
- Depends on `:core:domain` only (and Napier for the log). Used by `:composeApp` (`di/SyncModule`, no other file) and the `jvmTest` of `:data:persistance:db`. No Koin here.

## Verify
- `./gradlew :core:sync:jvmTest` — pure parts and the worker, in `src/commonTest`. The worker runs in virtual time over a `ScriptedRound` (`WorkerRun`).
- `./gradlew :data:persistance:db:jvmTest` — everything that touches rows, with `SyncWorld` (real SQL and triggers, `:tools:fake-sync` as server; two worlds on one server are two devices; `SelfSyncingDevice` runs the whole service on one in virtual time, `SetupDevice` one without an owner, through the first sign-in, and `SyncByItselfTest` is the acceptance test of #115, also for the repairs of a pull). No fake store: it would copy the rules of the triggers and the unique index (`ReadingTransaction` in `commonTest` only answers what the builder reads).
- `./gradlew :core:sync:pitestJvm` sees only the tests of this module: the pure rules of `sync.setup` (name its test classes in `-Ppitest.targetTests` without `CombinePlannerPropertyTest`, which alone takes longer than a command may run), `RemoteRowRule`, `KnownRevisionRule`, `WaitingRowRule`, `AckVerdict`, `AccountStateRule`, `OldCopyCheck`, `RosterRule`, `RubricRowMerge`, `RubricLevelKeys`, `LostGradeNames`, `LostSubject`, `RowChange`, `BatchBuilder` and what it uses, `Bisection`, `Blame` and the mappings of problems, `waitAfter`, `syncPhaseOf`, `RoundTiming`, `StreamWatch`, `LocalChangeWatch`, `SyncPermit`, `OwnEntryRule`, `OwnDeviceEntry`. In the suspend functions of the worker many mutants of the generated state machine survive. Mutants of all else (`Push*`, `Pull*`, `SyncRound*`, `SendLoop`, `OwnStore`, the freezer, the confirmer, the appliers, `ResyncStart`, `ResyncEnd`, `OldCopyReset`, `OldCopyEntries`, `madeAgainKeys`, `UnsentRowKeeper`, `LostGrades`, `LostLevels`, `DeletedElsewhere`, `NeededRows`, `ClassReturn`, `ScaleLevelsKeeper`, `WaitingRows` with its reader, `RosterRepair` with `RosterDoubts`, `ServerOrphans`, `DeviceEntryKeeper`, and in `sync.setup` the look, the take-over and the service) show as not covered: their tests are in the db module. `./gradlew :core:sync:ktlintCheck` exits 0 even with violations.
- CI compiles neither Wasm nor iOS: `./gradlew :core:sync:compileKotlinWasmJs :core:sync:compileKotlinIosSimulatorArm64`.

## Gotchas and open work
- A take-over reads every stored row and writes them in one transaction: not measured on a large database.
- A first sign-in whose stored rows contradict each other (`LocalContent` refuses them) fails every time as `TryLater` and changes nothing.
- Two new devices that both write to an empty account at the same moment: the batch of the slower one is refused, and the second look of its round takes over the account.
- Open: the check on two real devices (#115), and with a really copied database (#117).
- **Keep the check for a deleted account, and never delete local data because the server's tree is empty**: the marker can be cleared later by an admin script, and an empty tree proves no deletion. If it is cleared and the uid lives on, the next device creates epoch 1 again, which the others cannot tell from the old one.
