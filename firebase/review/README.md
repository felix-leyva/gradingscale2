# Review what is shared without an account

Shares made without an account are not in search until somebody
approves them. This script is how the owner does that, and how a reported or unwanted share is taken down.
It uses the Admin SDK, so it runs on your own computer with a key only you have.

## Set up, once

1. Install Node 22, then in this folder: `npm ci`.
2. In the Firebase console: Project settings, Service accounts, Generate new private key.
3. Move the file **outside the repository** and run `chmod 600` on it. The key opens the **whole** project,
   including every user's synced data under `/users`. Do not copy it around; delete it in the console if it
   may have leaked.

## Run

Set the two variables (the database URL is shown in the console under Realtime Database):

    export REVIEW_DATABASE_URL='https://<name>.<region>.firebasedatabase.app'
    export GOOGLE_APPLICATION_CREDENTIALS='/path/outside/the/repo/key.json'

| Command | What it does |
|---|---|
| `node review.mjs list` | One line per id that needs a look. Writes nothing |
| `node review.mjs review` | Walks the waiting shares, then the unlisted ones: approve, reject, skip, quit |
| `node review.mjs reports` | Walks the reported shares, those naming a person first: take down, skip, quit |
| `node review.mjs takedown <shareId>` | Removes one share, or whatever is left under its id. Asks first |

- Each run prints its target first. Before the first write it asks you to type the database name.
- **Reject and take down are the same**: the share, its entries and its reports are removed for good.
- A skipped report stays, so the share is listed again next time.
- The app sends one of three reasons: `person` (it names a student or another person; the app says these are
  looked at first), `offensive`, `other`. A hand-made request can send any text.
- "Changed meanwhile" means the owner changed or removed the share after it was shown. Run again.
- Run **one at a time**.

## Kinds in `list`

- `pending`: waits for your review.
- `unlisted`: not in search and never asked to be. Only a hand-made request creates one.
- `reported`: has a report since the share was made.
- `held`: a run was interrupted while deciding. Until the next `review`, `reports` or `takedown` releases it,
  the owner cannot stop sharing that item. So after a crash or a lost connection, run again soon.

A run stops when the database does not answer or the connection drops. The last write may or may not have
happened: `list` shows what is there.

## Limits

- An id with no item or no owner (made by the admin, or leftovers) cannot be held. Its takedown removes
  what is there at that moment.
- After a hand-over made by a hand-made request, the former owner's list can keep a line for a share that
  was taken down. It leads nowhere.

## Ban a user

A banned uid cannot publish. There is no command: in the console, set `banned/<uid>` to `true`.

- Find the uid **before** you take the share down, while no run is active: `shared/v1/owners/<shareId>`. It is the
  current owner, and a hand-made request can put any text there: `shared/v1/rate/<uid>/id` holds the uid's last share.
- A ban removes nothing. Take each share down.
- Any value bans, also `false`. Delete the node to lift it.
- A new anonymous session or a new account has a new uid.

## Copy or delete one account, on a request by email

`account.mjs` answers a person who writes to ask for their data or for its deletion, and a school which asks for a
teacher's account. **Check first that the request comes from the address of the account** (or, for a school, from the
contact named in its agreement): the script cannot know that. It takes the same key as above.

    export ACCOUNT_DATABASE_URL='https://<new>.europe-west1.firebasedatabase.app'
    export GOOGLE_APPLICATION_CREDENTIALS='/path/outside/the/repo/key.json'

| Command | What it does |
|---|---|
| `node account.mjs copy <email\|uid> <new file>` | Writes what is stored for the account to a new file that only you can read. Writes nothing to the server |
| `node account.mjs delete <email\|uid> --remove-shares` | Deletes the account, also what it shared |
| `node account.mjs delete <email\|uid> --keep-shares` | Deletes the account; what it shared stays online |

Both commands take only the database in `europe-west1`, which holds the accounts. The older one of the same project
holds the catalogue alone, and deleting a sign-in there would leave the data behind.

- `delete` shows counts of what is there, then asks for the database name and the uid. Without both, nothing changes.
- The order is the app's: the mark "being deleted" (the account can write nothing more), the shares and the sharer
  code, the synchronised data, the sign-in. After a stop, run the same command again.
- What stays is what the privacy policy lists: the mark, the time of the last publication, a ban, the retired sharer
  code and the backups. With `--keep-shares` also the shared items, which keep the account's uid and sharer code and,
  if the teacher filled it in, the name under "Shared by".
- What was stored under the anonymous ID of an installation is not found by address. Take such a share down with
  `review.mjs takedown`.
- The copy holds names and grades of pupils. It may not lie inside the repository. Send it over a secure channel,
  not by ordinary email, and delete it afterwards.

## Restore one teacher

`restore.mjs` restores one account from a database backup: see `RESTORE.md`.

## Copy the public catalogue to another instance

`catalogue.mjs` copies `countriesAndGrades` and `gradeScales`, and nothing else, from the source to the target
(an instance in `europe-west1`) and compares them. It takes the same key as above; both instances are in the
same project.

    export CATALOGUE_SOURCE_URL='https://<old>.firebaseio.com'
    export CATALOGUE_TARGET_URL='https://<new>.europe-west1.firebasedatabase.app'
    export GOOGLE_APPLICATION_CREDENTIALS='/path/outside/the/repo/key.json'

| Command | What it does |
|---|---|
| `node catalogue.mjs copy` | Lists the differences, asks for the target's database name, replaces the two nodes of the target and reads them back |
| `node catalogue.mjs compare` | Reads both sides as a signed-in client, lists the differences and says who may read signed out. Writes nothing |

- Each run prints both targets first. It ends with code 1 when the two sides differ.
- The source is only read, as a signed-in client, so its rules apply.
- Both commands stop when a node of the source has no entries: missing, empty, or not an object.
- `missing` is in the source and not in the target; `extra` is only in the target, and `copy` removes it.
- `compare` needs the two read rules of `../database.rules.json` on the target.

## Try it on the emulator

No key and no real project; Java 21 is needed. In `firebase/`:

    npx --yes firebase-tools@15.11.0 emulators:start --only database --project demo-gradingscale

In a second terminal, in `firebase/review/`, add a waiting share and look at it:

    curl -s -X PUT 'http://127.0.0.1:9000/shared/v1.json?ns=demo-gradingscale' -H 'Authorization: Bearer owner' -d '{
      "items": {"AAAAAAAAAAAAAAAAAAAAAA": {"type": "rubrics", "meta": {"country": "DE", "name": "Essay", "by": "BBBBBBBBBBBBBBBBBBBBBB"},
                "payload": "{}", "v": 1, "createdAt": 1, "listed": false}},
      "pending": {"AAAAAAAAAAAAAAAAAAAAAA": {"type": "rubrics", "country": "DE", "name": "Essay", "by": "BBBBBBBBBBBBBBBBBBBBBB", "createdAt": 1}},
      "owners": {"AAAAAAAAAAAAAAAAAAAAAA": "someone"}}'
    export FIREBASE_DATABASE_EMULATOR_HOST=127.0.0.1:9000
    export REVIEW_DATABASE_URL='http://127.0.0.1:9000?ns=demo-gradingscale'
    node review.mjs review

Unset `FIREBASE_DATABASE_EMULATOR_HOST` before you work on the real database again.

The tests run like the rules tests, from `firebase/`:

    npx --yes firebase-tools@15.11.0 emulators:exec --only database,auth --project demo-gradingscale "bash test/run.sh review/test"
