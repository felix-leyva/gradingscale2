# firebase/: Realtime Database rules

Security rules of cloud sync and sharing, and their tests against the database emulator. The rules are
the only server-side code of the app: what they allow, any client can do.

| Path | Content |
|---|---|
| `database.rules.json` | `/users`, `/accountState`, `/config` (sync architecture 6.4) and `/shared/v1` (sharing 4). Plain JSON, no comments |
| `test/support/cases/` | One case per refusal, each with its accepted control |
| `test/*.test.mjs` | One group per file; `test/support/harness.mjs` gives every group its own namespace and fails if a case's group has no file |

## Run

From this folder, with Node 22, Java 21 and no Firebase login:

    npx --yes firebase-tools@15.11.0 emulators:exec --only database --project demo-gradingscale "bash test/run.sh"

CI runs the same line (`.github/workflows/rules.yml`). The files run one at a time: the emulator can spin
for ever when several namespaces are created at once.

## Depends on / used by

- Depends on no module of the repository. The design is `gradingscale2design`, folder `sync/`: the rules are
  quoted in architecture 6.4 and sharing 4, which change with them.
- Used by CI only. The app does not read this folder; what its sync code sends (row keys and shape:
  `core/domain`, package `entities/sync`) has to pass these rules.
- `database.rules.json` is also what the sync transport's contract tests run against (`data/network`,
  `sync-transport.yml`), and `tools/fake-sync` repeats its `/users`, `/accountState` and `/config` rules in Kotlin:
  a change to those goes into the fake and the contract in the same PR.

## Rules for changing them

- **A refusal needs a control.** An emulator answers 401 for a broken request too, so each case also sends
  the same request without the fault and expects 200.
- **Isolate the condition.** A case proves a condition only if the request passes every other one. Check
  a new condition by replacing it with `true`: a test has to fail.
- **A batch hides paths.** One refused path refuses the whole `PATCH`, so test a path on its own.
- **`.validate` does not run on deletes.** What must not be deleted has to be refused by `.write`.
- **A shared item and its search or pending entry live and die together.** Without that, other content can be
  put behind a reviewed entry.
- **Anonymous users** are refused by the clause `auth.token.firebase.sign_in_provider !== 'anonymous'`.
- **The emulator is not the whole proof.** `real` in a case records that spike S0 (#94) also ran it on a real
  instance ('adapted': the anonymous clause replaced by `true`); no script here does that or reads the field.

## Never

- No instance URL, instance name, API key or token in this folder: the repository is public.
- No `firebase deploy` from this folder. `firebase.json` configures the emulator only and names no instance,
  so a deploy has to name its target on purpose.
