# firebase/report-mail/: an email when shared content needs a look

A Cloud Run service without dependencies, five Eventarc triggers and a log-based alert (#473). **Switched on for the
production database** (2027-01-02), by hand. `README.md` is the runbook: setup, trial, production, many emails, removal.

| Path | Content |
|---|---|
| `server.mjs` | The service: one fixed log line for every `POST`, whatever it holds |
| `triggers.txt` | Name, event and path of each trigger, separated by one space. The tests and the loop of the runbook read it |
| `alert.json` | The alert with the text of the email, in Spanish for the owner. The channel is added by the command |
| `test/` | `node:test`, one group per file. `triggers.test.mjs` runs the real service behind the database emulator with the real rules and `../test/support/sharing.mjs`; `emulator.mjs` starts the emulator alone, on free ports |

## Run

From `firebase/`, with Java 21 and without `npm ci`. The first command downloads the emulator; without it the tests fail:

    npx --yes firebase-tools@15.11.0 setup:emulators:database && bash test/run.sh report-mail/test

CI runs it in `.github/workflows/rules.yml`. Filters, region and roles of Eventarc and the alert are proved only by the
trial of the runbook: repeat it after every change here.

## Rules for changing it

- **The service never looks at the event**: body, headers and path hold report texts and uids. The line is a constant.
- **Never an event `written` or `deleted`.** The database refuses a write which would trigger too many functions, so a
  share with many reports could not be taken down.
- `updated` is needed for reports: after a share was published again, the same user may overwrite their report. An entry
  of `pending` can never be changed.
- **The two hours of `alert.json` are never shorter than 72 minutes**: 20 emails a day is Google's limit, and what comes
  after it is lost in silence. The text of the email names the two hours and a section of `README.md`: change them
  together.
- The signal is in `server.mjs` and in the filter of `alert.json`.
- A new path which needs the owner's look gets a line in `triggers.txt` and a case in `triggers.test.mjs`.
- No dependencies: nothing here has to be updated but the base image (`README.md`, "Cost and care").

## Never

- No instance name, project id, address or email in this folder: the repository is public. Tests use `demo-` names, and
  `alert.test.mjs` looks for them.
- No deploy and no other `gcloud` call that changes the project without the owner's yes for that step. CI deploys
  nothing.
