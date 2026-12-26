# :tools:fake-sync — the sync server in memory

## Purpose
Test-only: stands in for the Realtime Database and for the network to it, so that sync code is tested without an emulator. Nothing here ships.

## Public surface
- `FakeSyncServer` — status codes and JSON like the REST interface; `write`/`read` are the admin's view past the rules.
- `FakeSyncTransport` — a `SyncTransport` against it, with the same token checks and outcomes as the real one.
- `FakeNetwork` — `loseNextAnswer`, `dropNextRequest`, `holdNextRequest`/`deliverHeld` (late duplicate), `setOnline`, `requestCount`.
- `FakeAccountService.signedIn(uid)` and `unsignedIdToken` — tokens the fake and the database emulator accept.

## How it works
- A batch is applied whole or not at all, under the rules of `firebase/database.rules.json` for `/users`, `/accountState` and `/config` (`FakeRules`, `FakeAckRule`, `FakeRowRule`). `/shared` is not modelled. A refusal is a bare 401.
- Not modelled: numeric keys coming back as arrays. Row keys carry their collection and device ids are checked, so this interface cannot produce them.
- Token signatures and expiry are not checked.

## Depends on / used by
- Depends on `:core:domain`. Used by the tests of `:data:network`; the engine tests of #110 and later will too.

## Verify
- No tests of its own: the contract in `:data:network` is its test, run against this and against the emulator. A change to the rules changes `firebase/`, this module and the contract in one PR.
