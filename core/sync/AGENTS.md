# :core:sync — the sync engine

## Purpose
Decides what a device sends to the server and what it does with rows from there. Pure Kotlin over ports of `:core:domain`; it knows no SQL and no HTTP. Taking rows over is here (#111), sending comes with #110; nothing in the app uses it yet.

## Public surface
Package `de.felixlf.gradingscale2.sync`.
- `RowChange.between(LocalRow, KnownRow?)` — the one answer to "does this row differ from the server?".
- `PullChanges`, `PullProblem` — contract of a pull; `pullChanges(...)` builds it. #110 (after a refusal) and #115 call it.
- `ParkedRowReport` — for diagnostics: collection and reason of a row that could not be taken over, nothing else.

## How it works
- Design: `sync/sync-engine-architecture.md` §4-§8 (gradingscale2design).
- The ports are `SyncTransport` (server) and `SyncStore` (database, `entities.sync.store`), both in `:core:domain`, because `:data:*` may depend only on that.
- Everything that must hold together is one `SyncStore.transaction`. Never call the network or change the dispatcher inside it.
- A marked row need not have changed: only `RowChange` tells. Dirty (§7.1) = `changes.unsent(key) != null` **and** `RowChange` is `Upsert` or `Delete`.
- A damaged local row is neither sent nor a deletion; the server's copy may repair it.
- While a batch is in flight nothing is applied: the transaction that applies checks `outbox.batch() == null` itself.
- **Do not run a pull in the app before #113**: a pulled rubric deletes unsent grades on the criteria it no longer has.
- `minReadSchema` is checked by the caller, before it calls `PullChanges`.

### A pull (§6.5, §7)
- `PullChangesImpl` fetches pages of 2,000 rows; `PageApplier` makes each one transaction. In it: `PullBasis.problemIn` (uid, epoch and cursor still as when it was asked for, no batch), capture off, parked rows and page together, upserts parents first, tombstones children first, cursor, capture as before. A new step of #112 or #113 belongs into this order.
- A first download stores the epoch only after its last page and a second `meta()`. Another epoch fetches nothing.
- `RowApplier` gives each row one savepoint for content, `sync_row`, entries and its parked copy. Parking comes after it.
- Line 0 is `KnownRevisionRule`, the other lines `RemoteRowRule`:

| # | Local | Server | Action | Entry in `syncable` |
|---|---|---|---|---|
| 0 | any | known `rev` | skip, unless the row is parked and was not taken over | – |
| 1 | clean | upsert | write | dropped if there is one without a change |
| 2 | clean | tombstone | delete with children | unsent children `DISCARDED` |
| 3 | unsent, stored | upsert | keep local | stays; dropped if the content is the same now |
| 4 | unsent, stored | tombstone | delete with children | it and unsent children `DISCARDED` |
| 5 | unsent, deleted | upsert | stay deleted | stays, so the tombstone is sent |
| 6 | unsent, deleted | tombstone | nothing | dropped |

- After every line but 0 `sync_row` describes the server's row, also for 3 and 5: the next push builds on that `rev`. The rule goes before the question for parents, or a deletion made here would be parked and never sent.
- `DISCARDED` has the row key of the deleted thing in `last_error`. A child with a tombstone of its own names itself, not its parent.
- Children that go with their parent keep their `sync_row` alive with the old `rev`, as the server has them. #113 finds them by it.
- A tombstone is applied without readable content, but not if `c` does not fit its key. A class keeps its content in `sync_row`, for #113.

### Parking (`RowParking`)
| Reason | Tried again |
|---|---|
| `MISSING_PARENT`, `REFUSED`, `IN_USE` | with every pull |
| `UNDECODABLE` | by another `appVersion` |
| `NEWER_SCHEMA` | `rev` in `sync_row`: taken over, again when the app knows that `s`. Higher: refused, with every pull |

- Of a pulled and a parked version the higher `rev` counts, the pulled one if nobody can compare. A row without a readable `rev` is never skipped.
- A child of a deleted parent is parked, never dropped: the parent can come back on the next page. #113 decides about it after the last page.
- `IN_USE`: a class with evaluations or a scale a rubric needs stays, with the members or grades deleted in the same pull. Evaluations are not held back by their class: they are what keeps it.
- `PullChanges` must not call the push, which holds its lock meanwhile.

## Depends on / used by
- Depends on `:core:domain` only. Used by the `jvmTest` of `:data:persistance:db`; no Koin wiring before #115.

## Verify
- `./gradlew :core:sync:jvmTest` — pure parts, in `src/commonTest`.
- `./gradlew :data:persistance:db:jvmTest` — everything that touches rows, with `SyncWorld` (real SQL and triggers, `:tools:fake-sync` as server; two worlds on one server are two devices). No fake store: it would copy the rules of the triggers and the unique index.
- `./gradlew :core:sync:pitestJvm` (sees only the tests of this module: the two rules and `RowChange`); `./gradlew :core:sync:ktlintCheck` (exits 0 even with violations).
- `:composeApp` does not depend on this module yet, so compile the other targets here: `./gradlew :core:sync:compileKotlinWasmJs :core:sync:compileKotlinIosSimulatorArm64`.

## Gotchas and open work
- Open: sending (#110), rubric merge (#112; `KEEP_LOCAL` in `UpsertApplier` is the place, and `DueRow.known` has the old base), reconcile (#113), waking and wiring (#115), account and capture (#116), full resync (#117).
