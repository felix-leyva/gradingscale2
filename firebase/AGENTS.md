# firebase/: Realtime Database rules

Security rules of cloud sync and sharing, and their tests against the database emulator. The rules are
the only server-side code of the app: what they allow, any client can do.

| Path | Content |
|---|---|
| `database.rules.json` | `/users`, `/accountState`, `/config` (sync architecture 6.4) and `/shared/v1` (sharing 4). Plain JSON, no comments |
| `test/support/cases/` | One case per refusal, each with its accepted control. Sharing: `publish`, `limits`, `shape`, `entries` (an entry equals its item), `ownership`, `switches`, `bypass`, part of `foreign` and `queries` |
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
- **Every node under `/shared/v1` names its fields.** Each field has its own `.validate`, and the node ends with
  `"$other": { ".validate": false }`. A new field needs its rule and a case that breaks it.
- **Every `.validate` there starts with `newData.getPriority() === null`.** A priority is stored beside a value,
  in any size, and `$other` does not see it.
- **An entry says the same as its item.** `index`, `pending` and `byOwner` are compared with the item in the
  merged data of the request. A field that may be missing is compared on the entry, not on the field, whose
  rule does not run when it is absent.
- **`now` is checked on the node, not on the field.** A write to one other field does not run the rule of `at`
  and would keep the old time (`rate`, `reports`).
- **`owners/{id}` stays while the item exists**, and `items/{id}` goes only with its entries: stop sharing is one
  request (`removal` in `test/support/sharing.mjs`).
- **Anonymous users** are refused by the clause `auth.token.firebase.sign_in_provider !== 'anonymous'`.
- **An email account with an unconfirmed address shares like an anonymous user** (provisional, the owner confirms it
  before release). Under `/shared` the clause above therefore goes on with
  `(auth.token.firebase.sign_in_provider !== 'password' || auth.token.email_verified === true)`, in the three places
  that decide it: the switch and `listed` of an item, and a new search entry. Google and Apple accounts never depend
  on `email_verified`. Hand-over and stop sharing check neither clause.
- **The emulator is not the whole proof.** `real` in a case records that spike S0 (#94) also ran it on a real
  instance ('adapted': the anonymous clause replaced by `true`); no script here does that or reads the field.
  Measured on the emulator only: `getPriority()` and writes with a `.priority`, and what `.length` and `.val()` do with
  a number or an object. So a type check stays in front of them even where the emulator does not need it.

## Never

- No instance URL, instance name, API key or token in this folder: the repository is public.
- No `firebase deploy` from this folder. `firebase.json` configures the emulator only and names no instance,
  so a deploy has to name its target on purpose.
