# firebase/stop/: the automatic stop switch

A Cloud Run function which disables a database when Cloud Monitoring reports far more download traffic than normal
(#463). `README.md` is the runbook: setup, alert, switching on again. The switch by hand is
`../review/switch.mjs`.

| Path | Content |
|---|---|
| `index.mjs` | Wiring only: registers `stopDatabase`. The only file that needs a package |
| `onAlert.mjs` | One message: decode, decide, look at the database, disable, log; reads the list `STOP_INSTANCES` |
| `stopOrder.mjs` | Pure: does this message stop a database, and which |
| `management.mjs` | Client of the management API; `../review/switch.mjs` uses it too |
| `metadataToken.mjs` | Token of the account the function runs as |
| `test/` | `node:test` with fakes, one group per file |

## Run

From `firebase/`, without `npm ci`, emulator or network: `bash test/run.sh stop/test`. CI runs it in
`.github/workflows/rules.yml`. The emulator cannot disable a database.

`index.mjs` has no test. After a change to it or to the package, start it here and stop it once it listens:
`npm ci && npx functions-framework --target=stopDatabase --signature-type=cloudevent`.

## Rules for changing it

- **Every doubt means ignore.** A wrong stop takes sync from every teacher. A new condition goes into `stopOrder.mjs`,
  with a test that breaks it alone.
- **The name comes from `STOP_INSTANCES`**, never from the message, which only chooses among its entries.
- **Never the default database**: the function looks at the type first and disables a `USER_DATABASE` only.
- **It never switches on.** Its role has no permission for that, and only a person can know that the cause is gone.
- **Throw only where a retry can help**: Pub/Sub repeats the message then. The exception is a wrong `STOP_INSTANCES`,
  which must not look like a working switch.
- **The age of a message is its time of publishing**, which retries keep. A repeated notification of an open incident is
  a new message and counts: it is the retry after a failure of more than ten minutes.
- The log has no token, no link and no whole message.
- **Imports stay inside this folder**: only it is uploaded. `.gcloudignore` leaves out the tests.

## Never

- No instance name, project id, address, threshold or email in this folder: the repository is public. Tests use `demo-`
  names.
- No deploy and no other `gcloud` call that changes the project without the owner's yes for that step. CI deploys
  nothing.
- No default database in `STOP_INSTANCES` or in the alert, and no production database for a trial.

## Dependencies

`@google-cloud/functions-framework` only, pinned, without install scripts (`.npmrc`). Node 22, as in the deploy command.
