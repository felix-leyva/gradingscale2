# :core:sync — the sync engine

## Purpose
Decides what a device sends to the server and what it does with rows from there. Pure Kotlin over ports of `:core:domain`; it knows no SQL and no HTTP. Sending (#110), taking rows over (#111) and merging a rubric that both sides changed (#112) work, and nothing in the app starts them yet (#115).

## Public surface
Package `de.felixlf.gradingscale2.sync`.
- `RowChange.between(LocalRow, KnownRow?)` — the one answer to "does this row differ from the server?".
- `PushChanges` (`resolve`, `push`), `PushResult`, `SyncPause`, made by `pushChanges(...)` for one account and device.
- `PullChanges`, `PullProblem` — contract of a pull; `pullChanges(...)` builds it. `PushChanges` (after a refusal) and #115 call it.
- `ParkedRowReport` — for diagnostics: collection and reason of a row that could not be taken over, nothing else.

## How it works
- Design: `sync/sync-engine-architecture.md` §4-§8 (gradingscale2design).
- The ports are `SyncTransport` (server) and `SyncStore` (database, `entities.sync.store`), both in `:core:domain`, because `:data:*` may depend only on that.
- Everything that must hold together is one `SyncStore.transaction`. Never call the network or change the dispatcher inside it.
- A marked row need not have changed: only `RowChange` tells. Dirty (§7.1) = `changes.unsent(key) != null` **and** `RowChange` is `Upsert` or `Delete`.
- A damaged local row is neither sent nor a deletion; the server's copy may repair it.
- While a batch is in flight nothing is applied: the transaction that applies checks `outbox.batch() == null` itself.
- **Do not run a pull in the app before #113**: a pulled rubric, also a merged one, deletes unsent grades on the criteria it no longer has.
- `minReadSchema` is checked by the caller, before it calls `PullChanges`.

### A pull (§6.5, §7)
- `PullChangesImpl` fetches pages of 2,000 rows; `PageApplier` makes each one transaction. In it: `PullBasis.problemIn` (uid, epoch and cursor still as when it was asked for, no batch), capture off, parked rows and page together, upserts parents first, tombstones children first (but rubrics before members and classes: a rubric takes its evaluations along, which would keep the class), cursor, capture as before. A new step of #113 belongs into this order.
- **A pull has no upper limit.** Rows come in the order of `updatedAt`, so one that is written again meanwhile moves to a later page. Never stop at `lastWrite`: such a row would be in no page, and "not here" would not mean "does not exist". The last page is the one without `nextSince`; the cursor can be newer than the `lastWrite` read before.
- **Deletions wait for the last page.** On a page before it the tombstone of a stored row is parked as `IN_USE`, that of a row that is not stored is applied at once. So upserts go before tombstones across pages, and members, grades and children go in one transaction with their parent, wherever their tombstones were. After an interruption the waiting rows are held, and the last page of the next pull applies them, also without news.
- A first download asks `meta()` once more before its last page, and that page's transaction stores the epoch. If the epoch changed, the pages before stay and the next call goes on from the cursor. Another epoch fetches nothing.
- `RowApplier` gives each row one savepoint for content, `sync_row`, entries and its parked copy. Parking comes after it.
- Line 0 is `KnownRevisionRule`, the other lines `RemoteRowRule`:

| # | Local | Server | Action | Entry in `syncable` |
|---|---|---|---|---|
| 0 | any | known `rev` | skip, unless the row is parked and was not taken over | – |
| 1 | clean | upsert | write | dropped if there is one without a change |
| 2 | clean | tombstone | delete with children | unsent children `DISCARDED` |
| 3 | unsent, stored | upsert | keep the local change; a rubric is merged | see "Line 3" |
| 4 | unsent, stored | tombstone | delete with children | it and unsent children `DISCARDED` |
| 5 | unsent, deleted | upsert | stay deleted | stays, so the tombstone is sent |
| 6 | unsent, deleted | tombstone | nothing | dropped |

- After every line but 0 `sync_row` describes the server's row, also for 3 and 5: the next push builds on that `rev`. The rule goes before the question for parents, or a deletion made here would be parked and never sent.
- `DISCARDED` has the row key of the deleted thing in `last_error`. A child with a tombstone of its own names itself, not its parent.
- Children that go with their parent keep their `sync_row` alive with the old `rev`, as the server has them. #113 finds them by it.
- A tombstone is applied without readable content, but not if `c` does not fit its key. A class keeps its content in `sync_row`, for #113.

### Line 3 (`UnsentRowKeeper`, §7.3)
- Same content on both sides: nothing is merged or written, the entry is dropped. Else a rubric becomes the result of `RubricRowMerge` (`RubricThreeWayMerge` for the parts, the same rule for `sortKey` and `sourceShareId`); every other row stays as it is here. Contents are compared by `ContentHash`, never by `equals`.
- Entry: dropped if the result is the server's row; untouched, `FAILED` too, if it is the local row; else `PENDING`, also if it was `FAILED`, because the content is new. Capture is on for that one mark only.
- `sync_row` gets the **server's** row, never the merged one: it is the base of the next merge, also of a second pull before the push.
- No usable base (`sync_row` missing, known as deleted, body damaged, or a living row without a body because `BatchConfirmer` could not read the stored batch body) or a result with ids that a save would refuse: local is kept whole and sent. A missing base comes back with the next pull of a newer server row or the next confirmed push.
- SQLite refuses the merged rubric: parked as `REFUSED`, nothing changed, and it is held, so later edits of this rubric wait with it. It is freed when the cause goes, when a newer server version can be merged, or when the local edit wins the refused part. Never "keep local" instead: that would send it over the other device's work.
- Levels come from the stored scales, and the page has applied its scales and grades before its rubrics. A scale that is not stored only means that no text is dropped. Known limit: one grade deleted from a scale that stays leaves its text in the rubric.
- **For #113**: lines 1 and 3 write through `ContentWriter`, the one place to hook in. Unsent grades must be set aside **before** that write (`rowWriter.unsentBelow` lists candidates), because a pass after the rows no longer finds them, and their entries must be settled there too, or the next push sends tombstones for grades the server has. `RubricMergeTableTest.a_merge_that_takes_the_server_tree_deletes_grades_like_line_1` states today's behaviour and changes with it.

### Parking (`RowParking`)
| Reason | Tried again |
|---|---|
| `MISSING_PARENT`, `REFUSED` | with every page |
| `IN_USE` | on the last page of every pull |
| `UNDECODABLE` | by another `appVersion` |
| `NEWER_SCHEMA` | `rev` in `sync_row`: taken over, again when the app knows that `s`. Higher: refused, with every pull |

- Of a pulled and a parked version the higher `rev` counts, the pulled one if nobody can compare. A row without a readable `rev` is never skipped.
- A tombstone at the known `rev` never runs again: the teacher may have made the row again since. An applied one of a newer schema stays parked until the app knows that `s`, because the server refuses a row with a lower `s` than the one it has, and with it the whole batch. Then only the entry is removed (for a class its content goes to `sync_row` once more) and the new row can be sent.
- A child whose parent is not stored here is parked, never dropped, also if the parent is known as deleted: it can come back on the next page. #113 decides about it after the last page. While the tombstone of a stored parent still waits, the child is stored like any other and goes with the parent on the last page; its `sync_row` stays alive, so #113 finds it.
- `IN_USE` is a tombstone that waits for the last page. It is no fault and never reported. One that failed before (`REFUSED`, `NEWER_SCHEMA`) keeps that reason while it waits, or it would be reported with every pull.
- Until PR 3 of #113 `IN_USE` can stay after a complete pull too: a class with evaluations or a scale a rubric needs stays, with the members or grades deleted in the same pull. Evaluations are not held back by their class: they are what keeps it.
- `PullChanges` must not call the push, which holds its lock meanwhile.

## Sending
- `PushRun` is one call: settle the batch in flight, drop pending rows that would send nothing (`UnchangedRows`, also offline), then `SendLoop`: freeze (`BatchFreezer`), send (`BatchSender`) and confirm (`BatchConfirmer`) until nothing can be sent. `ServerReader` is what the call reads; its one forced token refresh is per call. No waiting or retrying inside: `TryLater` leaves that to #115.
- Only the ack proves arrival. `ack.batch` is ours: confirm. Else `ack.seq >= batch.seq`: it can never land, its rows are pending again. Else still open: the same bytes go again. A batch found at the start of a call is always treated as unknown, so app start needs no step of its own.
- `OwnStore` wraps every transaction: another uid or device id in `sync_state` ends the call as `StateMismatch` and writes nothing. Do not use `SyncStore` directly here.
- Two workers on one database are kept apart by the batch id in each `Outbox` call; the `Mutex` covers one instance only.
- `BatchBuilder` + `PendingRowReader`: upserts parent-first up to 500 rows or 1 MB, tombstones child-first only after all upserts. A row whose parent is not alive on the server or in the batch waits, without an error; so do held rows and children of a held tombstone. A row that can never be sent is `FAILED` with an `EncodeProblem` name or `DAMAGED`: codes only, never text of the row.
- Confirming takes rev, hash and base from the frozen body and writes `sync_*` tables only, so no screen reloads. The epoch is stored only by the batch that created it.
- A stored batch whose body is damaged is never sent: its ack confirms it from the frozen entries (without a base), else it is given up.

## Refused batches
The server never says why, so the engine finds out (§4.3).
- `RefusalCheck` rules out everything but the batch: it landed, the token was old (the same batch goes again), sign-in, address or a deleted account (nothing can be written, the batch stays), a gate or another epoch.
- `BatchGiveUp` takes a batch back: a burn spends its number, and only an ack that has passed the number unfreezes the rows. Never release a batch without that: a late copy could still land.
- The first refusal of a call blames nothing: pull, then the same size again. After that `Bisection` halves until one row is refused alone. That row is accused if a pull changed nothing about it, and then rows go one by one until one is accepted. Pull and check run only at the first refusal and for a single row.
- An accused row need not be bad: wrong rules refuse good rows too. `Blame` judges per `RowGroup` (collection + upsert or deletion). `FAILED` needs an accepted row of the group in the same call, or that at most two rows of it were refused in all. Three without an accepted one close the group for the call; they stay `PENDING`, go to the end of the queue, and the result is `TryLater`. Ten accused rows end the call.
- Codes in `last_error`, never rename one: `REFUSED_UPSERT` / `REFUSED_DELETE` are provisional and tried once more (five per call) when a row of the group is accepted; `REFUSED` is final, and only an edit sends the row again.
- `BlameStore` compares row and rev again in the transaction that settles, because an edit of a `PENDING` row leaves no trace.
- For #115: a `TryLater` can mean three or more bad rows, which cost a few refused batches in every call. It needs a long backoff and must not wake on the engine's own writes to `syncable`. Moving and retrying rows uses `changes.mark`, which needs capture on.

## Depends on / used by
- Depends on `:core:domain` only. Used by the `jvmTest` of `:data:persistance:db`; no Koin wiring before #115.

## Verify
- `./gradlew :core:sync:jvmTest` — pure parts, in `src/commonTest`.
- `./gradlew :data:persistance:db:jvmTest` — everything that touches rows, with `SyncWorld` (real SQL and triggers, `:tools:fake-sync` as server; two worlds on one server are two devices). No fake store: it would copy the rules of the triggers and the unique index (`ReadingTransaction` in `commonTest` only answers what the builder reads).
- `./gradlew :core:sync:pitestJvm` sees only the tests of this module: `RemoteRowRule`, `KnownRevisionRule`, `RubricRowMerge`, `RowChange`, `BatchBuilder` and what it uses, `Bisection`, `Blame` and the mappings of problems. Mutants of all else (`Push*`, `Pull*`, `SendLoop`, `OwnStore`, the freezer, the confirmer, the appliers, `UnsentRowKeeper`) show as not covered: their tests are in the db module. `./gradlew :core:sync:ktlintCheck` exits 0 even with violations.
- `:composeApp` does not depend on this module yet, so compile the other targets here: `./gradlew :core:sync:compileKotlinWasmJs :core:sync:compileKotlinIosSimulatorArm64`.

## Gotchas and open work
- Open: reconcile (#113), waking and wiring (#115), account and capture (#116), full resync (#117).
