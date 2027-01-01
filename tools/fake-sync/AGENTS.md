# :tools:fake-sync — the sync server in memory

## Purpose
Test-only: stands in for the Realtime Database and for the network to it, so that sync code is tested without an emulator. Nothing here ships.

## Public surface
- `FakeSyncServer` — status codes and JSON like the REST interface; `write`/`read` are the admin's view past the rules, `update` is the admin's multi-path commit with the server's time; `refusesRow` refuses more than the rules do, `expire` refuses a token. `advanceTime` moves the clock of the server, which else goes 1 ms per write: then every row stays in the overlap of a pull, and a row that a device skipped heals by itself.
- `FakeSyncTransport` — a `SyncTransport` against it, with the same token checks and outcomes as the real one.
- `FakeAccountDeletionServer` — an `AccountDeletionServer` against it, likewise.
- `FakeNetwork` — `loseNextAnswer`, `dropNextRequest`, `holdNextRequest`/`deliverHeld` (late duplicate), `setOnline`, `requestCount`.
- `FakeAccountService.signedIn(uid)` (`refreshedToken`: what a forced refresh brings) and `unsignedIdToken` — tokens the fake and the database emulator accept; its session is signed in as the same account until `signOut` or `signInAs` (another account); `reload` confirms the address once `isLinkOpened`. `emailVerified` (default true) is the claim that an email account needs to sync; null leaves it out.

## How it works
- A batch is applied whole or not at all, under the rules of `firebase/database.rules.json` for `/users`, `/accountState` and `/config` (`FakeRules`, `FakeAckRule`, `FakeDeviceRule`, `FakeTermsRule`, `FakeRowRule` with `FakeParentRule` and `FakeContentRule`; who may sync: `FakeIdentity`). `/shared` is not modelled. A refusal is a bare 401.
- An account needs accepted terms (`meta/terms`, #476) before its first push: a test writes them with `write` or calls `acceptTerms`.
- Not modelled: numeric keys coming back as arrays. Row keys carry their collection and device ids are checked, so this interface cannot produce them.
- Not modelled: priorities (no code can send one) and writes under `/accountState` other than the marker (`markForDeletion`).
- Fields are checked on the row as it would be after the batch. The real rules look only at what the batch writes, so a wrong field put there by `write` refuses the next push here and not on the server.
- Token signatures and expiry are not checked; `expire` stands for the hour that has passed.

## Depends on / used by
- Depends on `:core:domain`. Used by the tests of `:data:network`, of `:core:usecases:impl` (deleting an account) and, for the sync engine, of `:data:persistance:db` (`SyncWorld`).

## Verify
- No tests of its own: the contract in `:data:network` is its test, run against this and against the emulator. A change to the rules changes `firebase/`, this module and the contract in one PR.
