# :core:sync — the sync engine

## Purpose
Decides what a device sends to the server and what it does with rows from there. Pure Kotlin over ports of `:core:domain`; it knows no SQL and no HTTP. So far only the base that sending (#110) and applying (#111) share: nothing in the app uses it yet.

## Public surface
Package `de.felixlf.gradingscale2.sync`.
- `RowChange.between(LocalRow, KnownRow?)` — the one answer to "does this row differ from the server?".
- `PullChanges`, `PullProblem` — contract of a pull; #111 implements it, #110 (after a refusal) and #115 call it.

## How it works
- Design: `sync/sync-engine-architecture.md` §4-§8 (gradingscale2design).
- The ports are `SyncTransport` (server) and `SyncStore` (database, `entities.sync.store`), both in `:core:domain`, because `:data:*` may depend only on that.
- Everything that must hold together is one `SyncStore.transaction`. Never call the network or change the dispatcher inside it.
- A marked row need not have changed: only `RowChange` tells. Dirty (§7.1) = `changes.unsent(key) != null` **and** `RowChange` is `Upsert` or `Delete`.
- A damaged local row is neither sent nor a deletion; the server's copy may repair it.
- While a batch is in flight nothing is applied: the transaction that applies checks `outbox.batch() == null` itself.
- `PullChanges` must not call the push, which holds its lock meanwhile.

## Depends on / used by
- Depends on `:core:domain` only. Used by the `jvmTest` of `:data:persistance:db`; no Koin wiring before #115.

## Verify
- `./gradlew :core:sync:jvmTest` — pure parts, in `src/commonTest`.
- `./gradlew :data:persistance:db:jvmTest` — everything that touches rows, with `SyncWorld` (real SQL and triggers, `:tools:fake-sync` as server; two worlds on one server are two devices). No fake store: it would copy the rules of the triggers and the unique index.
- `./gradlew :core:sync:pitestJvm`; `./gradlew :core:sync:ktlintCheck` (exits 0 even with violations).
- `:composeApp` does not depend on this module yet, so compile the other targets here: `./gradlew :core:sync:compileKotlinWasmJs :core:sync:compileKotlinIosSimulatorArm64`.

## Gotchas and open work
- Open: sending (#110), applying (#111), rubric merge (#112), reconcile (#113), waking and wiring (#115), account and capture (#116), full resync (#117).
