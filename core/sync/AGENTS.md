# :core:sync — the sync engine

## Purpose
Decides what a device sends to the server and what it does with rows from there. Pure Kotlin over ports of `:core:domain`; it knows no SQL and no HTTP. Sending works (#110), applying is missing (#111), and nothing in the app starts it yet (#115).

## Public surface
Package `de.felixlf.gradingscale2.sync`.
- `RowChange.between(LocalRow, KnownRow?)` — the one answer to "does this row differ from the server?".
- `PushChanges` (`resolve`, `push`), `PushResult`, `SyncPause`, made by `pushChanges(...)` for one account and device.
- `PullChanges`, `PullProblem` — contract of a pull; #111 implements it, #110 (after a refusal) and #115 call it.

## How it works
- Design: `sync/sync-engine-architecture.md` §4-§8 (gradingscale2design).
- The ports are `SyncTransport` (server) and `SyncStore` (database, `entities.sync.store`), both in `:core:domain`, because `:data:*` may depend only on that.
- Everything that must hold together is one `SyncStore.transaction`. Never call the network or change the dispatcher inside it.
- A marked row need not have changed: only `RowChange` tells. Dirty (§7.1) = `changes.unsent(key) != null` **and** `RowChange` is `Upsert` or `Delete`.
- A damaged local row is neither sent nor a deletion; the server's copy may repair it.
- While a batch is in flight nothing is applied: the transaction that applies checks `outbox.batch() == null` itself.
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
- `./gradlew :core:sync:pitestJvm` (only `RowChange`, the builder, `Bisection`, `Blame` and the mappings are tested here; all else shows as not covered, its tests are in the db module); `./gradlew :core:sync:ktlintCheck` (exits 0 even with violations).
- `:composeApp` does not depend on this module yet, so compile the other targets here: `./gradlew :core:sync:compileKotlinWasmJs :core:sync:compileKotlinIosSimulatorArm64`.

## Gotchas and open work
- Open: applying (#111), rubric merge (#112), reconcile (#113), waking and wiring (#115), account and capture (#116), full resync (#117).
