# firebase/review/: the owner's scripts

Six Node command lines: `account.mjs` copies or deletes one account on a request by email (#359), `review.mjs` for
shares that wait for review, reports about items and people, takedown and bans (sharing 4, sharing-moderation 6),
`catalogue.mjs`, which copies the public catalogue to another instance and compares the two, `restore.mjs`, which
restores one teacher's account from a database backup (sync architecture 15, #117), `deployRules.mjs`, which
publishes the rules to one database (#374), and `switch.mjs`, which switches one database off and on (#463). All but the
last two open the database with the Admin SDK, which **bypasses `../database.rules.json`** where a connection is the admin's: the scripts keep the server
invariants themselves. `README.md` and
`RESTORE.md` are for the person who runs them.

| Path | Content |
|---|---|
| `account.mjs`, `accountData.mjs` | `copy` and `delete`: arguments and questions; what an account has and the steps of its deletion |
| `review.mjs` | Arguments, confirmation, the six commands and the walk of reported items; `catalogue.mjs` uses its terminal and confirmation |
| `peopleWalk.mjs` | The walk of one sharer code and the questions of a ban |
| `earlierWalk.mjs` | The walk of the reports about shares which are gone or replaced |
| `notice.mjs` | Before a removal or a ban: who gets a statement of reasons, and the statement (#468) |
| `address.mjs` | The email address behind a uid, asked once per uid in a run |
| `statement.mjs`, `templates/` | The language, the phrases and the emails in `en`, `de`, `es`. The script fills `{…}`, the owner `[…]`; `receipt.txt` and `decision.txt` are for the owner alone |
| `find.mjs` | Finds a share by a text of its `meta`, for a notice by email (#467) |
| `prompts.mjs` | Questions and writes which both walks need |
| `stop.mjs` | `Stop`: a reason to end the run, printed as it is |
| `environment.mjs` | `--env`, which database is development or production, and the list of test accounts |
| `deployRules.mjs` | Publishes `../database.rules.json` to exactly one database, from a temporary folder. Refuses, with `--check` too, a database outside `europe-west1` and the project's default one |
| `switch.mjs` | `status`, `off` and `on` of one database through the management API; its client is `../stop/management.mjs`, shared with the function that stops a database by itself |
| `people.mjs` | Reports about people, the shares of a code, whom a ban reaches, the ban, dismiss |
| `catalogue.mjs` | `copy` and `compare` of `/countriesAndGrades`, `/gradeScales` and `/exampleRubrics`; its two addresses and their checks |
| `database.mjs` | Target and key checks, connections, and the review's queue, hold, approve, takedown |
| `restore.mjs` | `check`, `run` and `resume`: arguments, questions, and which phase of a found record leads where |
| `restoreSteps.mjs` | The steps that write, from the pause to the removal of the record |
| `restoreCredential.mjs` | What `restore.mjs`, `catalogue.mjs` and `switch.mjs` sign in with: a service-account key or the person's own Google login |
| `restorePlan.mjs`, `restoreRows.mjs` | Pure: what is written, in which order and parts; the shape of a row |
| `restoreFile.mjs`, `restoreServer.mjs`, `restoreText.mjs` | The backup file; paths, reads and commits; what `check` prints |
| `show.mjs` | Database text made safe for a terminal |
| `test/` | `node:test` against the emulator (`switch` with a fake API, because the emulator cannot disable), one group per file and a namespace of its own (`catalogue` uses two; `restore*` start from the fixture in `core/domain/src/jvmTest/resources/sync/restore/`); shares are made with `../test/support/sharing.mjs` |

Run `npm ci` here, then the line at the end of `README.md`. CI runs it in `.github/workflows/rules.yml`.

## Rules for changing it

- **No script opens a real database without `--env`** (#374), and it has no default. `targetFrom` checks it. A new script
  uses `environmentFrom` and `targetFrom`, prints "Target" through `shownDatabase`, and gets a test for a database of the
  other environment.
- **`databaseFrom` does not check the environment**: only for a database which the script cannot write, now the source of
  `catalogue.mjs`.
- **`deployRules.mjs` checks the host and the name, and needs both** (`requireRulesTarget`). The Firebase command line gets
  only the name, so the name of the default database with a wrong `europe-west1` host would still reach it; a database of
  another region is not always named like the default one. No flag turns this off: the released old app reads the default
  database without signing in, and these rules would refuse it. `FIREBASE_REALTIME_URL` is refused because it redirects
  the Firebase command line.
- **`switch.mjs` switches a `USER_DATABASE` only**, in both directions and without a flag that allows more: the default
  database serves the released old app. It refuses the emulator, and asks for the database name in both environments.
- **Its `x-goog-user-project` goes with a login only** (`isLogin`): the API refuses a login without it, and a key may lack
  the permission that it needs.
- What counts as development is the name rule of `../AGENTS.md`; its cases are in `../database-addresses.json`.
- **`account.mjs delete --env development` deletes no sign-in outside `GRADINGSCALE_TEST_ACCOUNTS`**, and looks before
  anything is written: both environments share the sign-ins. Data without a sign-in may go. On the emulator without
  `--env` the list is not read.
- **`account.mjs` deletes like the app** (marker, shares and sharer code, data, sign-in; `AccountDeletionSteps`). A new
  path which holds something of an account goes into `accountData.mjs`, into both the copy and the deletion, with a test.
- Its database and sign-in are either both real or both emulators, and a real database is the one in `europe-west1`:
  the sign-in is the project's, the data is that database's. Print counts and ids, never a value.
- Rows go in parts (`ROWS_PER_WRITE`), because the server refuses one write which removes a very large tree.

- **A new path under `/shared/v1` that belongs to an item goes into `takeDown`** and into the places `takedown` names, with a test.
- Reports that name a person come first, about items and about people in one walk: the app's report sheet promises it
  (`person`, `ReportReason`).
- **A takedown removes `owners/{id}`**, the only path to the account of a handed-over share, so the walks offer the
  bans before it. Ask for each uid alone, with the places which name it: an owner can plant another teacher's uid.
- **The address is looked up before a removal**, never after, and only on the way to one: `list`, skip and dismiss look nothing up.
- **A notice never blocks a takedown** (`withoutThrowing`, `addressOf`). The sign-in lookup is the one call with a time limit of its
  own instead of `answered()`, which would end the run. The question after the notice is the gate.
- **The uid behind the code goes before the owner** as the recipient, when it has an address (`recipientOf`): an owner can plant
  another teacher's uid, and a statement to them would tell a stranger about the share.
- Addresses and statements go to the terminal only: no file, no database, no message of an error. A statement says nothing of who
  reported or what the report said.
- All three languages of a template say the same. Its rule sentences are those of `rules_*` in `core/ui` (`strings.xml`),
  word for word: `statement.test.mjs` compares them.
- `review.mjs` and `account.mjs` need both emulators or neither (`requireSameEmulators`): the Admin SDK would ask the real
  sign-in service about an emulator's uids.
- **The end of the input at a ban question ends the run** (`answersBan`). `isYes` counts it as no, and a takedown
  follows a declined ban.
- **A takedown removes only the reports about a person which name the item's code.** Others are about an earlier
  share under the id. (`account.mjs delete --remove-shares` removes all of them, with all `reports` under the id.)
- **Take all down does the shares with a report about the person last**, and keeps them after one which was not
  done: the code is listed only while a report names it.
- The ids of a code are collected before they are shown: check `meta.by` again on the item which is shown.
- **A reported share and a reported sharer**: the walk takes the person first. Every takedown of a single share
  prints the reports about its sharer which it removes (`noteRemovedReports`), before its question.
- **A takedown looks first whether the input was closed** (`decide`, `inputEnded` of `terminal()`): Ctrl-C while no
  question is open does not end the process.
- **`/banned/retired` is never written**, from no source. `/banned` is the one node the review writes outside `/shared/v1`.
- **A report about an item outlives it too** (stop sharing, account deletion in the app): one older than the item under its id,
  or without an item, is listed and can be dismissed (`reportsAbout`). Nothing else: no takedown, no ban. Dismiss must
  never reach a report about the current item.
- **A report about a person outlives its item**: it is grouped by its own `by`, and is shown when the item is gone
  or replaced. The shares of a code are those whose item carries it now.
- **Dismiss removes only what was printed**, each report on its own and only while it is unchanged.
- **The hold depends on the rules.** It moves `owners/{id}` to `!review!<uid>`, which freezes a share only while
  every client write to an item or its entries checks `owners/{id}` or `!data.exists()`. A rule that allows a
  write on another ground breaks approve.
- **`owners/{id}` and every other value are client-written text.** Print through `show.mjs`; build a path from a
  value only after checking that it is one key.
- **Never read `items` whole.** Anyone can fill it with payloads of 200,000 characters.
- **Every database operation goes through `answered()`**, so a run exits instead of writing late.
- The search entry is built from the item, never copied from `pending`, with its sharer code (`meta.by`: the app leaves out
  an entry without one), and without `nameKey`, `cityKey` or
  `subjectKey`: the app computes them.
- **`catalogue.mjs` never opens the source as admin**, with a key or with a login, and never tries again in another way
  when the source refuses. Both commands get a read function for it, opened as a
  signed-in client (`databaseAuthVariableOverride`), so the source's rules apply and nothing can write to it.
  `compare` reads both sides that way, which also proves their rules; only `copy`'s target is the admin's.
- **Only the three catalogue nodes move**, in one `update`, and the target has to be a `europe-west1` instance. A new node
  needs its level in `ENTRY_LEVELS`: how deep an entry lies, for the counts and the differences.
- **A source node has to be an object with entries**, for `copy` and `compare`: else the target would be spoiled,
  or two empty sides would pass as the same.
- Read the catalogue one node after the other: a read still open when a refusal closes the connection never
  settles, and its time limit holds the run.

### `restore.mjs`

- **Not free to change**: the record `/maintenance/restore` is made in one commit with the pause and removed last; what
  `pushEnabled` was comes from the record only; acks and devices are never touched; a deleted account is never restored.
- **Phases of the record.** `writing`: `run` plans and writes again, `resume` refuses. `written` (in the commit of the last
  rows and the epoch): no row and no epoch is written again. `released` (in the commit that ends the pause): teachers write
  again, so only the record goes, and the switch stays as it is.
- **The same backup is not restored twice.** The commit that ends the pause also writes `/maintenance/restored/{uid}`
  (`fileHash`, `epoch`, `at`); `run` without `--again` refuses that file, or a second restore would turn what the teacher
  wrote since into tombstones. `resume --incomplete` and the clean-up of a deleted account remove the note.
- After a stop the owner is sent to `resume`, then to `run`, in every message and in `RESTORE.md`. `resume` without a
  record writes nothing.
- Only the call that made the pause may end it when the second plan fails: an earlier one may have written parts.
- **After every part the account is complete in itself**, or a device that pulls it half restored deletes or sets aside
  rows on its own: tombstones of criterion grades, living rows parents first, the other tombstones children first.
- **A tombstone of a rubric or a class keeps `v`**, from the backup or, if only the server has the row, from there. A backup
  in which one is deleted while a living evaluation names it restores it as living (`returning` in `restorePlan.mjs`): the
  devices would bring it back from `v` as well, and the evaluation with its grades would be deleted otherwise. Only if
  the evaluation's other parent can live too; without `v` the evaluation goes.
- **Accepted terms for students' data** (`meta/terms`, #476) come back from the backup, as they were, with the last rows and only
  if the server has none at that moment: the pause does not stop the teacher from accepting a newer version. Without one in
  the backup none is made up. They are not part of the digest.
- **The marker of a deletion is read before and after each part and after the release.** A part that lands after the
  teacher's deletion brings names back, so marker and record together mean: remove the tree.
- Everything the database could refuse is refused by the plan, before the pause. A new envelope field, collection or
  kind of content field in the rules has to be known to `restoreRows.mjs`.
- The digest in the record tells `resume`, which has no backup, that all rows arrived.
- Print counts and ids, never a value of a row; no message of the JSON parser or the SDK, because it can quote one.
- Only `restore.mjs`, `catalogue.mjs` and `switch.mjs` take the login file of `gcloud auth application-default login`
  (`type: authorized_user`), as an alternative to the key (`credentialIn`); `keyIn`, which the other scripts use, refuses
  it. They always pass a
  credential made from the named file, and refuse any other file: without one the SDK would look for sign-ins itself.
- The fixture `current`, `backup`, `expected` (rows in the order of writing) is shared with the tests of the sync engine:
  change all three together. `RestorePlan.kt` in the tests
  of `data/persistance/db` repeats `restorePlan.mjs`, `AccountRestore.kt` what `restoreSteps.mjs` writes: a changed rule goes into both.

## Dependencies

`firebase-admin` only, pinned, without optional packages or install scripts (`.npmrc`). The `overrides` in
`package.json` hold two `@firebase/database*` packages at versions that run on Node 22; newer ones require
Node 24. Remove the overrides when the script and CI move to Node 24.

## Never

No instance URL, instance name, key or token in this folder: the repository is public. Tests use the emulator
and `demo-` names only.
