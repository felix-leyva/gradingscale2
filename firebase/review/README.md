# Review shares, reports and bans

Shares made without an account are not in search until somebody
approves them. This script is how the owner does that, how a reported or unwanted share is taken down, and how a
person is banned. It uses the Admin SDK, so it runs on your own computer with a key only you have.

## When an email arrives

Google Cloud sends an alert by email when somebody reports something or shares without an account. Two hours after it, run
`node review.mjs list --env production`, then `review` for what waits and `reports` for what was reported. Some faults
are silent (`../report-mail/README.md`, "What stays silent"), so also run `list` **every three months** without an alert
(set a calendar reminder).

A notice by email does **not** wait for this routine: confirm its receipt and decide **without undue delay**
("Notices and statements of reasons" below). A suspected threat to someone's life or safety goes to the police **at
once** (same section).

Turn on notifications for this mailbox: notices and orders from authorities don't wait for the routine and are answered
without undue delay.

## Set up, once

1. Install Node 22, then in this folder: `npm ci`.
2. In the Firebase console: Project settings, Service accounts, Generate new private key.
3. Move the file **outside the repository** and run `chmod 600` on it. The key opens the **whole** project,
   including every user's synced data under `/users`. Do not copy it around; delete it in the console if it
   may have leaked.

## Development or production: `--env`

Every script needs `--env development` or `--env production` for a real database, and there is no default. A database
whose name ends in `-test` or `-dev` is a development database, every other one is production. A script stops before it
opens a database of the other kind, and its "Target" line begins with `development` or `PRODUCTION`. With the emulator
the flag may be left out.

Both kinds share the sign-ins of the project. So `account.mjs delete --env development` deletes only a sign-in which is
on the list of test accounts, by address or uid, separated by commas:

    # ~/.config/gradingscale2/development/environment.properties
    GRADINGSCALE_TEST_ACCOUNTS=first@example.com,second@example.com

If `GRADINGSCALE_CONFIG_DIR` is set, the folder it names takes the place of `~/.config/gradingscale2`. Without the file
or the line, no sign-in can be deleted in development. The development app reads the same line; a variable of that name
counts for the app only, not for the scripts.

| | Development | Production |
|---|---|---|
| When | Any time | **Only with the owner's OK for this run** |
| Addresses | The `…-test` database, for every `…_DATABASE_URL` and `CATALOGUE_TARGET_URL` | The database that is meant |
| Sign-in | The key or the login below. Both reach **every** database of the project: only the address and `--env` choose | The same |
| Shares, reports, bans | `node review.mjs <command> --env development` | `node review.mjs <command> --env production` |
| One account | `node account.mjs copy\|delete … --env development` | `node account.mjs copy\|delete … --env production` |
| Restore | `node restore.mjs check\|run\|resume … --env development` | `node restore.mjs check\|run\|resume … --env production` |
| Catalogue | `node catalogue.mjs copy\|compare --env development` | `node catalogue.mjs copy\|compare --env production` |
| Rules | `node deployRules.mjs --env development` | `node deployRules.mjs --env production` |
| Off and on | `node switch.mjs status\|off\|on --env development` | `node switch.mjs status\|off\|on --env production` |

The owner's review of shares (above) needs no extra OK. A raw `firebase` or `curl` command checks nothing: name
the project **and** the instance in it, because without an instance it means the default database, which the published
app reads.

Two rules for the app's builds:

- **The address of the `-eu` database never goes into a `local.properties`.** Branches from before #374 build it into
  every app. Pass it as a variable of the one production command:
  `GRADINGSCALE_SHARED_URL=… ./gradlew … -Pgradingscale.env=production`.
- **Before the first production build with accounts on a computer that ran development builds** from before #374
  (desktop, Android emulators): what they stored lies where production keeps its data, and the app could sync it to
  production. List it, names and dates only: the data and config folders and the keychain entries named
  `de.felixlf.gradingscale2`, the browser data of `localhost`, the emulators with `de.felixlf.gradingscale`. The owner
  decides for each whether it is moved, deleted or kept, and the build waits for that.

## Run

Below, `--env …` stands for one of the two. Set the two variables (the database URL is shown in the console under Realtime Database):

    export REVIEW_DATABASE_URL='https://<name>.<region>.firebasedatabase.app'
    export GOOGLE_APPLICATION_CREDENTIALS='/path/outside/the/repo/key.json'

| Command | What it does |
|---|---|
| `node review.mjs list --env …` | One line per id that needs a look, then one per reported person. Writes nothing |
| `node review.mjs review --env …` | Walks the waiting shares, then the unlisted ones: approve, reject, skip, quit |
| `node review.mjs reports --env …` | Walks the reported shares and people, those naming a person first: take down, dismiss, skip, quit. Then the reports about earlier shares: dismiss, skip, quit |
| `node review.mjs takedown <shareId> --env …` | Removes one share, or whatever is left under its id. Asks first |
| `node review.mjs ban <code> --env …` | Bans who is behind a sharer code. Asks for each uid |
| `node review.mjs find <text> --env …` | Finds the id of a share by its name, "Shared by", city or subject, for a notice by email: a notice names no id. Put a text with spaces in quotes. Writes nothing |

- Each run prints its target first. Before the first write it asks you to type the database name.
- **Reject and take down are the same**: the share, its entries and its reports are removed for good. A report
  about a person which names another code stays: it is about an earlier share under the same id, by somebody else.
- **Dismiss** removes the reports which were printed and keeps the share. Of more than 20, the rest stay.
- A skipped report stays, so the share or person is listed again next time.
- The app sends one of three reasons: `person` (it names a student or another person; the app says these are
  looked at first), `offensive`, `other`. A hand-made request can send any text.
- "Changed meanwhile" means the owner changed or removed the share after it was shown. Run again.
- Ctrl-C while a takedown runs stops the run before the next one.
- Run **one at a time**.

## Kinds in `list`

- `pending`: waits for your review.
- `unlisted`: not in search and never asked to be. Only a hand-made request creates one.
- `reported`: has a report since the share was made.
- `person-reported`: a sharer code with reports about the person behind it.
- `reported-earlier`: reports about a share which is gone, or was replaced under the same id.
- `held`: a run was interrupted while deciding. Until the next `review`, `reports` or `takedown` releases it,
  the owner cannot stop sharing that item. So after a crash or a lost connection, run again soon.

A run stops when the database does not answer or the connection drops. The last write may or may not have
happened: `list` shows what is there.

## Reports about earlier shares

A report about an item stays on the server when its author stops sharing it, also when the account is deleted in the
app (`account.mjs delete --remove-shares` removes them with the share). The page about account deletion says that they
stay until we have dealt with them, so look at them and dismiss them.

`reports` walks them after everything which is online, those naming a person first. There is nothing to take down and
nobody to ban, only **dismiss**: it removes the printed reports about the earlier share, never one about the share
which is under the id now, nor one written since. A takedown of the id removes them too, also the takedown of a share
which is under it now, without printing them.

## Reports about a person

Every share carries a **sharer code**: random, one per account or installation, so it links what the same
identity shared. A report about a person stays when its owner stops sharing the item; only a takedown of that
share (or of what is left under its id) or "dismiss" removes it.

For a code, `reports` prints the reports, then the shares which carry the code now: with their content where a
report about the person came from, in one line otherwise (`takedown <shareId>` shows the content, answer `n`).
A report whose item is gone, or was replaced under the same id, says so.

When a reported share's sharer has reports about them too, `reports` walks the person first: "take all down" covers
the share, which is then not walked again.

- **Take all down** asks once, then offers the bans (below), then takes each share down, those a report came from
  last. If one is not done, those stay, so the code is still listed: run `reports` again. The same after a run
  which was interrupted.
- **Dismiss** removes the printed reports about this person.
- A takedown of a single share (`takedown`, or a reject in `review` or `reports`) removes the reports about its
  sharer which were sent from it. It prints them before its question, with the number of other shares which carry
  the code. If they were the only ones, `list` no longer names the code afterwards, although those shares stay.

`ban <code>` prints the shares a code still has, also when `list` no longer names it. `takedown` prints the codes
which reports about people under the id name.

## Limits

- An id with no item or no owner (made by the admin, or leftovers) cannot be held. Its takedown removes
  what is there at that moment.
- After a hand-over made by a hand-made request, the former owner's list can keep a line for a share that
  was taken down. It leads nowhere.
- A hand-made request can make a listed share without a search entry. While no report about its sharer was sent
  from it, neither `reports` nor `ban <code>` finds it, so **the printed shares of a code can be incomplete**.
  `takedown <shareId>` still removes it.

## Ban a user

A banned uid cannot publish. `ban <code>` can name two uids for one person, which differ after a share was handed
from an anonymous session to an account:

- `publisherUids/<code>`: the uid behind the code.
- `owners/<shareId>` of each share with the code: its current owner. A hand-made request can put any text there,
  also another teacher's uid, so **read where a uid comes from before you answer `y`**.

To decline a ban answer `n` or press Enter. Ctrl-C and Ctrl-D at a ban question end the run: the takedown which
was to follow does not happen.

**Ban before you take down.** A takedown removes `owners/<shareId>`; afterwards `ban <code>` finds only the uid
behind the code. In `reports`, take down offers the bans first; declining them still takes down. `takedown` and
the reject of `review` do not ask: `takedown` prints the code and the owner before its question, so answer `n`,
run `ban <code>`, then `takedown` again.

- Nobody to ban: the owner removed every share and the account was deleted (the code says `"retired"`).
- A ban removes nothing. Take each share down.
- To lift a ban, delete `banned/<uid>` in the console. Any value there bans, also `false`.
- A new anonymous session or a new account has a new uid and a new code.

## Notices and statements of reasons

EU law (Digital Services Act) asks us to answer who sends a notice, and to tell the person whose share we remove, or
whom we ban, what we did and why. Nothing is sent by the script: you send the emails yourself, from
gradingscaleapp@gmail.com. The texts are in `templates/`, in `en`, `de` and `es`.

| When | Text | To whom |
|---|---|---|
| A notice by email arrives | `receipt.txt` | Who sent it, for every notice |
| You decided about it, also when the share stays | `decision.txt` | Who sent it. It never names who shared |
| You took a share down | `removal.txt`, filled in by the script | Who shared it, if there is an address |
| You banned somebody | `ban.txt`, filled in by the script | The banned person, if there is an address |

1. **Act on a notice by email without undue delay**, not at the next routine check. Send the receipt first, then decide.
2. `find` the share. It ignores case, accents and spacing, and looks for the whole text within one field, so try a
   short part. Several shares can match: compare the country and the date. "Nothing found." can also mean that the
   share is already gone, for example because its owner stopped sharing it. If you need more, ask with the receipt.
3. `takedown <id>` shows the share, then the address and the statement of reasons, then asks. `review`, `reports` and
   `ban` print them in the same place. **Answer `n` first if you still need to copy anything**: after a takedown the
   statement cannot be printed again.
4. Replace or delete every `[…]`. Send only after the script said "Done." (or "Banned:"). After "Take all down" remove
   the lines of the shares which it lists as "Not removed". After "Failed:" or "Changed meanwhile" run again: the
   statement is printed again.
5. Send the decision to who sent the notice.

- "We decided this …": check that this sentence is true before you send. Any report on file sets it to "after a report
  we received about your sharing", also when you decided for another reason.
- The templates link the page with the sharing rules, which is online only once the web app is published with accounts; until then delete that line from the email.
- The language follows the country of the share. For another language take the text from `templates/` and fill in the
  `{…}` yourself.
- "no address": an anonymous sign-in or a deleted account. There is nobody to write to.
- "NOT CONFIRMED": the address may be a stranger's. Send it all the same: the text says what to do if it was not them.
- "address NOT looked up": note the uid. Look it up in the Firebase console under Authentication, Users.
- "probably planted, do not send": somebody else wrote this uid into the share. The statement is for the other one.
- "It cannot be proven that this uid shared it": compare the uid with what you know before you send.
- **The output holds personal data.** Do not paste it into issues, chats or logs.
- **A development run shows real sign-ins**, because both environments share them. Send nothing from it.

**If someone's life or safety may be in danger** (Art. 18): if anything makes you suspect that a crime which threatens it has
happened, is happening or is likely to happen, tell the police of the country concerned at once, with everything you
have. If the country is not clear, tell Europol or the police where you live. Copy what the script shows **before** the
takedown, and keep it outside the repository.

## Copy or delete one account, on a request by email

`account.mjs` answers a person who writes to ask for their data or for its deletion, and a school which asks for a
teacher's account. **Check first that the request comes from the address of the account** (or, for a school, from the
contact named in its agreement): the script cannot know that. It takes the same key as above.

    export ACCOUNT_DATABASE_URL='https://<new>.europe-west1.firebasedatabase.app'
    export GOOGLE_APPLICATION_CREDENTIALS='/path/outside/the/repo/key.json'

| Command | What it does |
|---|---|
| `node account.mjs copy <email\|uid> <new file> --env …` | Writes what is stored for the account to a new file that only you can read. Writes nothing to the server |
| `node account.mjs delete <email\|uid> --remove-shares --env …` | Deletes the account, also what it shared |
| `node account.mjs delete <email\|uid> --keep-shares --env …` | Deletes the account; what it shared stays online |

Both commands take only the database in `europe-west1`, which holds the accounts. The older one of the same project
holds the catalogue alone, and deleting a sign-in there would leave the data behind.

- `delete` shows counts of what is there, then asks for the database name and the uid. Without both, nothing changes.
- The order is the app's: the mark "being deleted" (the account can write nothing more), the shares and the sharer
  code, the synchronised data, the sign-in. After a stop, run the same command again.
- What stays is what the privacy policy lists: the mark, the time of the last publication, a ban, the retired sharer
  code, reports about shares which were withdrawn before and the backups. With `--keep-shares` also the reports about
  the kept shares and the shared items, which keep the account's uid and sharer code and,
  if the teacher filled it in, the name under "Shared by".
- What was stored under the anonymous ID of an installation is not found by address. Take such a share down with
  `review.mjs takedown`.
- `account.mjs delete` prints no address. If you ever delete an account because of illegal use, note the address and write
  the statement of reasons **before** you run it. `review.mjs takedown <shareId>` or `ban <code>` prints the address
  (answer `n`); without a share, look the uid up in the Firebase console under Authentication, Users. Start from the text
  that `takedown` prints.
- The copy holds names and grades of pupils. It may not lie inside the repository. Send it over a secure channel,
  not by ordinary email, and delete it afterwards.

## Restore one teacher

`restore.mjs` restores one account from a database backup: see `RESTORE.md`.

## Copy the public catalogue to another instance

`catalogue.mjs` copies `countriesAndGrades`, `gradeScales` and `exampleRubrics`, and nothing else, from the source to the
target (an instance in `europe-west1`) and compares them. It takes the same key as above, or your own Google login
(`RESTORE.md`, "Sign in"); both instances are in the same project. `--env` is about the **target**: the source is only
read, so it may be production in both cases. `copy --env production` refuses a development source, because nothing done
in development may reach production.

    export CATALOGUE_SOURCE_URL='https://<old>.firebaseio.com'
    export CATALOGUE_TARGET_URL='https://<new>.europe-west1.firebasedatabase.app'
    export GOOGLE_APPLICATION_CREDENTIALS='/path/outside/the/repo/key.json'

| Command | What it does |
|---|---|
| `node catalogue.mjs copy --env …` | Lists the differences, asks for the target's database name, replaces the three nodes of the target and reads them back |
| `node catalogue.mjs compare --env …` | Reads both sides as a signed-in client, lists the differences and says who may read signed out. Writes nothing |

- An entry of `gradeScales` may have two optional texts, which the import dialog shows: `source` (a plain `https://` address
  without port or user name; anything else is not shown) and `checked` (`yyyy-MM-dd`). Older apps ignore them.
- Each run prints both targets first. It ends with code 1 when the two sides differ.
- The source is only read, as a signed-in client, so its rules apply. If it refuses, the script stops and has written
  nothing. That a real database accepts this with your own Google login has not been tried: if it does not, ask the
  owner before you use a key instead.
- Both commands stop when a node of the source has no entries: missing, empty, or not an object.
- `missing` is in the source and not in the target; `extra` is only in the target, and `copy` removes it.
- A difference is one line per country, scale or example (`exampleRubrics/v1/<language>/<id>`), and the counts count the same.
- `compare` needs the read rules of `../database.rules.json` on the target.

## Publish the rules

`deployRules.mjs` publishes `../database.rules.json` to one database, and to no other of the project. It uses the
sign-in of the Firebase command line (`npx firebase-tools@15.11.0 login`), not the key. Before a deploy firebase-tools
reads which is the project's default instance (metadata only; its rules and data are not touched).

    export RULES_DATABASE_URL='https://<name>.europe-west1.firebasedatabase.app'
    export RULES_PROJECT='<id of the project>'

**Never publish these rules to the default database of the project.** It serves the released old app, which reads without
signing in, and has rules of its own. The script refuses it, and every database outside `europe-west1`, with `--check`
too. A raw `firebase deploy` or the console does not refuse.

| Command | What it does |
|---|---|
| `node deployRules.mjs --env … --check` | Shows the target and what would run. Deploys nothing |
| `node deployRules.mjs --env …` | Publishes the rules. Production asks for the database name first |

A plain `firebase deploy` in `firebase/` publishes no rules, because `firebase.json` names no database.

## Switch a database off and on

`switch.mjs` disables one database, for example in an emergency, and enables it again. While
it is off, **nobody** can read or write it: the app works offline and syncs later, and the other scripts here fail. Its
data is kept.

    export SWITCH_DATABASE_URL='https://<name>.<region>.firebasedatabase.app'
    export SWITCH_PROJECT='<id of the project>'
    export GOOGLE_APPLICATION_CREDENTIALS="$HOME/.config/gcloud/application_default_credentials.json"

Use your own Google login (`RESTORE.md`, "Sign in"): the key of the Admin SDK may not have the permission to disable.

| Command | What it does |
|---|---|
| `node switch.mjs status --env …` | Shows the full name, the state (`ACTIVE` or `DISABLED`) and the type. Writes nothing |
| `node switch.mjs off --env …` | Disables the database. Asks for its name first |
| `node switch.mjs on --env …` | Enables it again. Asks for its name first |

- The default database of the project is refused, for `off` and `on`: it serves the released old app.
- After an error look with `status`: the change may have happened.
- **Before `on`** close the incident of the alert or snooze it, else the function of `../stop/` can stop the database again:
  `../stop/README.md`, "Switch it on again".

## Try it on the emulator

No key and no real project; Java 21 is needed. In `firebase/`:

    npx --yes firebase-tools@15.11.0 emulators:start --only database,auth --project demo-gradingscale

In a second terminal, in `firebase/review/`, add a waiting share and look at it:

    curl -s -X PUT 'http://127.0.0.1:9000/shared/v1.json?ns=demo-gradingscale' -H 'Authorization: Bearer owner' -d '{
      "items": {"AAAAAAAAAAAAAAAAAAAAAA": {"type": "rubrics", "meta": {"country": "DE", "name": "Essay", "by": "BBBBBBBBBBBBBBBBBBBBBB"},
                "payload": "{}", "v": 1, "createdAt": 1, "listed": false}},
      "pending": {"AAAAAAAAAAAAAAAAAAAAAA": {"type": "rubrics", "country": "DE", "name": "Essay", "by": "BBBBBBBBBBBBBBBBBBBBBB", "createdAt": 1}},
      "owners": {"AAAAAAAAAAAAAAAAAAAAAA": "someone"}}'
    export FIREBASE_DATABASE_EMULATOR_HOST=127.0.0.1:9000
    export FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099
    export REVIEW_DATABASE_URL='http://127.0.0.1:9000?ns=demo-gradingscale'
    node review.mjs review

Unset both `…_EMULATOR_HOST` variables before you work on the real database again.

The tests run like the rules tests, from `firebase/`:

    npx --yes firebase-tools@15.11.0 emulators:exec --only database,auth --project demo-gradingscale "bash test/run.sh review/test"
