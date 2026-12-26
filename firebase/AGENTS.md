# firebase/: Realtime Database rules

Security rules of cloud sync and sharing, and their tests against the database emulator. The rules are
the only server-side code of the app: what they allow, any client can do.

| Path | Content |
|---|---|
| `database.rules.json` | `/users`, `/accountState`, `/config` (sync architecture 6.4) and `/shared/v1` (sharing 4). Plain JSON, no comments |
| `test/support/cases/` | One case per refusal, each with its accepted control |
| `test/*.test.mjs` | One group per file; `test/support/harness.mjs` gives every group its own namespace |

## Run

From this folder, with Node 22, Java 21 and no Firebase login:

    npx --yes firebase-tools@15.11.0 emulators:exec --only database --project demo-gradingscale "bash test/run.sh"

CI runs the same line (`.github/workflows/rules.yml`).

## Rules for changing them

- **A refusal needs a control.** An emulator answers 401 for a broken request too, so each case also sends
  the same request without the fault and expects 200.
- **Isolate the condition.** A case proves a condition only if the request passes every other one. Check
  a new condition by replacing it with `true`: a test has to fail.
- **A batch hides paths.** One refused path refuses the whole `PATCH`, so test a path on its own.
- **`.validate` does not run on deletes.** What must not be deleted has to be refused by `.write`.
- **Anonymous users** are refused by the clause `auth.token.firebase.sign_in_provider !== 'anonymous'`.
  It occurs 8 times; keep its exact text.
- **A case also describes what the real server is asked** (`real`): the order in `cases.mjs` matters there,
  because `epoch` can be written once per user and users are shared between cases.

## Never

- No instance URL, instance name, API key or token in this folder: the repository is public.
- No `firebase deploy` from this folder. `firebase.json` configures the emulator only and names no instance,
  so a deploy has to name its target on purpose.
