# firebase/: Realtime Database rules

Security rules of the public catalogue, cloud sync and sharing, and their tests against the database emulator.
The rules are the only server-side code that decides what a client may do: what they allow, any client can do.

| Path | Content |
|---|---|
| `database.rules.json` | `/countriesAndGrades`, `/gradeScales` and `/exampleRubrics` (the catalogue: any session reads, no client writes), `/users`, `/accountState`, `/config` (sync architecture 6.4) and `/shared/v1` (sharing 4). Plain JSON, no comments |
| `review/` | The owner's scripts (waiting shares, reports, takedown and bans; copy of the catalogue; restore of one teacher; copy or deletion of one account; deploy of the rules; a database off and on), with their own `AGENTS.md`, npm package and tests |
| `stop/` | The function that disables a database when its download traffic is far above normal (#463), with its own `AGENTS.md`, npm package, tests and runbook. By hand: `review/switch.mjs` |
| `report-mail/` | The service, triggers and alert which send the owner an email when something is reported or waits for review (#473), with its own `AGENTS.md`, tests and runbook. Switched on in production |
| `catalogue/exampleRubrics.v1.json` | The example rubrics (#350) as the owner uploads them to `/exampleRubrics/v1`: language, id, example. `ExampleRubricDataTest` (`composeApp`) checks it. `review/catalogue.mjs` copies this node from one database to another, it does not upload the file; the steps are in `catalogue/README.md` |
| `database-addresses.json` | Addresses that are a development database, a production one or neither: the cases which every implementation of the name rule (below) is tested with |
| `test/support/cases/` | One case per refusal, each with its accepted control. Catalogue: `catalogue`, `exampleRubrics`. Sync: `content` (what `v` holds), `keys`, `parents`, `versions` (envelope, ack, epoch), `schema`, `meta` (ack, device entry, priorities), `atomicity`, `deletion`, `identity`, `studentTerms` (the accepted terms for students' data). Sharing: `publish`, `limits`, `shape`, `entries` (an entry equals its item), `ownership`, `switches`, `bypass`, `banned`, `sharer` (the code of whoever shares), `terms` (the accepted sharing rules), `personReports`, part of `foreign` and `queries`. The owner's scripts: `maintenance` |
| `test/*.test.mjs` | One group per file; `test/support/harness.mjs` gives every group its own namespace and fails if a case's group has no file |
| `test/support/sync.mjs` | Bodies of a push. `batch()` accepts the terms for students' data in the first push of an account (`seedTerms`: accepted before). `upsert()` sends full content (`contents`); `family()` builds one row per collection, each under the others |
| `test/support/sharing.mjs` | Bodies of sharing. `publication()` claims the user's code (`codeOf`) while the server has none for them, so it is asynchronous: build a body right before it is sent |
| `test/support/golden.mjs` | Reads the golden rows of `core/domain` (`src/jvmTest/resources/sync/v1/`); `content` sends them through the rules |

## Run

From this folder, with Node 22, Java 21 and no Firebase login:

    npx --yes firebase-tools@15.11.0 emulators:exec --only database,auth --project demo-gradingscale "bash test/run.sh"

CI runs the same line (`.github/workflows/rules.yml`), followed by the tests of `review/` (after `npm ci` there):
`bash test/run.sh review/test`. The tests of `stop/` need neither emulator nor `npm ci`: `bash test/run.sh stop/test`. The tests of `report-mail/` start the emulator themselves and need no `npm ci` either:
`npx --yes firebase-tools@15.11.0 setup:emulators:database && bash test/run.sh report-mail/test`. The files run one at a time: the emulator can spin for ever when several
namespaces are created at once.

## Depends on / used by

- The tests read the golden rows of `core/domain`: a change of the row format shows here at once. A new collection or a
  removed golden file fails the case on purpose. Nothing else of the repository is used.
- The design is `gradingscale2design`, folder `sync/`: the rules are quoted in architecture 6.4 and sharing 4, which
  change with them.
- The rules and their tests are used by CI only, `review/` by the owner. The app does not read this folder; what its sync code sends (row keys and shape:
  `core/domain`, package `entities/sync`) has to pass these rules.
- The catalogue clients (`data/network`, `GradeScaleApiImpl`, `ExampleRubricApiImpl`) read the three catalogue nodes with
  the anonymous token; their `*EmulatorTest`s run them against these rules. On an instance which serves the catalogue,
  every deploy of rules has to contain the three nodes, or import stops working.
  This file never goes to the default database, which has rules of its own (see "Never").
- `database.rules.json` is also what the sync transport's contract tests run against (`data/network`,
  `sync-transport.yml`), and `tools/fake-sync` repeats its `/users`, `/accountState` and `/config` rules in Kotlin:
  a change to those goes into the fake and the contract in the same PR. The convergence tests of the sync engine
  (`data/persistance/db`, `convergenceEmulatorTest`, by hand and not in CI) upload it too.
- The contract of the shared catalogue (`data/network`, `Shared*Contract`) runs against the `/shared` rules too;
  `FakeSharedRules` in that module's tests repeats the part of them which decides its outcomes.
- `report-mail/triggers.txt` names the paths of `reports`, `personReports` and `pending`: a change of one of them goes
  there too, and then its trial has to be repeated.
- `review/` relies on the `owners` clauses of `/shared/v1`: its hold on `owners/{id}` freezes a share while the
  owner decides. A new write path or clause there has to keep that (`review/AGENTS.md`).
- `/maintenance` (`restore`, `restored`) belongs to `review/restore.mjs`. No rule names it, so no client reads or writes
  it: keep that.

## Rules for changing them

- **A refusal needs a control.** An emulator answers 401 for a broken request too, so each case also sends
  the same request without the fault and expects 200.
- **Isolate the condition.** A case proves a condition only if the request passes every other one. Check
  a new condition by replacing it with `true`: a test has to fail.
- **A batch hides paths.** One refused path refuses the whole `PATCH`, so test a path on its own.
- **`.validate` does not run on a deleted node.** What must not be deleted has to be refused by `.write`. The rule of the
  parent does run, so a field that the parent requires cannot be removed alone (emulator only).
- **A shared item and its search or pending entry live and die together.** Without that, other content can be
  put behind a reviewed entry.
- **Every node names its fields.** Under `/shared/v1`, and in rows, acks and the deletion marker, each field has its own
  `.validate`, and the node ends with `"$other": { ".validate": false }`. A new field needs its rule and a case that
  breaks it.
- **`v` and device entries accept unknown small fields** (number, boolean, text of at most 1,000), so that a release can
  add an optional field without a rules deploy (architecture 14.2). A new collection, a new envelope field, a longer text
  or another type needs the rules **first**.
- **A field of `v` has one rule for all collections.** Only the required fields and the parents depend on `c`. A field
  name must therefore keep its type everywhere.
- **`sortKey` is any whole number, `sourceShareId` any text of at most 1,000.** The app's decoder takes no fraction.
  The keys it writes are times in ms or old `rowid`s, but no sign or range is required. `sourceShareId` has no form:
  an import writes the 22 characters of a `/shared` id to the database (#129), nothing uploads one yet, and the golden rows carry other text.
- **Every `.validate` in the file starts with `newData.getPriority() === null`.** A priority is stored beside a value,
  in any size, and `$other` does not see it.
- **An entry says the same as its item.** `index`, `pending` and `byOwner` are compared with the item in the
  merged data of the request. A field that may be missing is compared on the entry, not on the field, whose
  rule does not run when it is absent. Required fields of a row are checked on the node for the same reason.
- **The rules follow `p1`-`p3`, not the ids in `v`.** An id in `v` that names a deleted row is accepted.
- **Only the tombstone of a class or a rubric may keep `v`** (#407), the last living version: an evaluation on another device can need
  the parent back. It is optional, because a device may not have it, and if it is there it passes every rule of `v`. All other
  tombstones hold no content, so that names and grades leave the server. `SyncBase.isKept` (`core/domain`), `FakeRowRule`
  (`tools/fake-sync`) and `KEPT_COLLECTIONS` (`review/restoreRows.mjs`) name the same collections: change them together, and
  deploy the rules before an app that sends more, or the server refuses those deletions.
- **`p1`-`p3` are bounded by their own rule**, to 768 characters of the key alphabet. On a living row the parent has to
  exist; on a tombstone nothing else looks at them.
- **`now` is checked on the node, not on the field.** A write to one other field does not run the rule of `at`
  and would keep the old time (`rate`, `reports`, `personReports`, both `terms`, `acks`, `devices`).
- **`owners/{id}` stays while the item exists**, and `items/{id}` goes only with its entries: stop sharing is one
  request (`removal` in `test/support/sharing.mjs`).
- **Anonymous users** are refused by the clause `auth.token.firebase.sign_in_provider !== 'anonymous'`.
- **`meta/terms` is the acceptance of the terms for students' data** (#476): `v` and the server time, its `v` only rises, and it
  goes only with the tree. `/shared/v1/terms` are the sharing rules, something else. `meta/epoch` needs it, and the first push
  of an account writes the epoch: so nothing is uploaded for the first time without it. An account that has an epoch is not
  asked. A case which expects an epoch to be refused for another reason seeds the terms first. Deploy these rules
  **before** an app that asks: older rules refuse the acceptance, and then no new account can sync.
- **Under `/shared` an email account with an unconfirmed address shares like every account** (owner decision,
  2026-12-27): its share is in search at once. The anonymous clause stands alone in the three places that decide
  review (the switch and `listed` of an item, and a new search entry), and no rule there reads `email_verified`.
- **Every item carries the sharer code of who published it** (`meta/by`, sharing-moderation in the design, #298). `publishers/{uid}`
  holds the code and `publisherUids/{code}` the uid; each is accepted only with the other in the merged data, is written
  once, and only the own `publishers` entry can be read. `index` and `pending` repeat the code, `byOwner` does not. A
  hand-over keeps the code of the item.
- **A code is never free again.** After the deletion marker the account removes `publishers/{uid}` and sets
  `publisherUids/{code}` to `retired` in one request, so nobody can publish under the code of a share that stayed online.
- **An item needs `terms/{uid}/v` equal to `/config/sharing/termsVersion`**, 1 while that is missing. The field must be a
  whole **number** of at least 1: with anything else (`"2"`, 1.5) the app counts sharing as switched off. Raise it only
  when an app with that version of the text is out: older ones then say "Update the app to share".
- **`personReports/{id}/{uid}` names the code the item carries now**, else like `reports`. Nobody reads it, and stop sharing leaves it.
- **`/banned/{uid}` stops publishing only** (#139): the create clause of an item refuses the uid, so it has no new
  entry either. Stop sharing, hand-over and reports stay. No client can read or write the list; `review/` writes it (`ban`).
- **Under `/users` every `.read` and `.write` but one has that clause and a second one**,
  `(auth.token.firebase.sign_in_provider !== 'password' || auth.token.email_verified === true)`; Google and Apple
  accounts never depend on `email_verified`. Sync needs a confirmed address, for reading too: with only the writes
  refused, the app would look for a bad row. The exception is the delete of the tree after the marker, and
  `/accountState` has no such clause either: an account with a mistyped address must be deletable.
- **After the marker the tree goes only as a whole**, and again when it is gone already: the app deletes it with one request and
  repeats that one after a lost answer (#123, `RtdbAccountDeletionServer` in `data/network`).
- **After the marker no share can be added and the existing ones can still be removed**, confirmed address or not. The app
  relies on both when it takes the shares offline while deleting an account (#138).
- **The emulator is not the whole proof.** `real` in a case records that spike S0 (#94) also ran it on a real
  instance ('adapted': the anonymous clause replaced by `true`); no script here does that or reads the field.
  A test instance accepted the file as of 2026-12-27 (size, expression length, nested groups in the key pattern);
  only signed-out requests were tried there. It was deployed there again after #214.
  Measured on the emulator only: `replace`, `beginsWith` and `%`, the email clause with real tokens, `getPriority()` and
  writes with a `.priority`, and what `.length` and `.val()` do with a number or an object. So a type check stays in
  front of them even where the emulator does not need it.

## Development and production

A database whose name ends in `-test` or `-dev` is a development database, every other one is production (#374).
Addresses of this computer and `*.invalid` count as development too. **Never give a production instance such a name.** `review/environment.mjs`
decides by it. A change of the rule goes into `database-addresses.json` first.

## Never

- No instance URL, instance name, API key or token in this folder: the repository is public.
- No `firebase deploy` from this folder. `firebase.json` configures the emulator only and names no instance, so it would
  publish no rules. `review/deployRules.mjs` publishes them, to the one database it is given.
- **Never these rules on the default database.** It serves the released old app, which reads the scales without signing
  in, and has rules of its own: the scales are public, the examples need a session, nobody writes (#413).
  `deployRules.mjs` refuses it; a raw `firebase deploy` or the console does not.
- **The function in `stop/` is deployed by hand, with the owner's yes for each step** (`stop/README.md`); CI never does it.
  Never list a database which builds without accounts read.
- **`report-mail/` is deployed by hand too**, with the owner's yes for each step (`report-mail/README.md`).
- **No trigger for an event `written` or `deleted`**, here or in the console: the database refuses a write which would
  trigger too many functions, so a share with many reports could not be taken down.
