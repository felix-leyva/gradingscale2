# Restore one teacher from a database backup

`restore.mjs` puts one account back to the state of a backup, while all others stay as they are. It runs on your own
computer with the key of `README.md` or with your own Google login.

> **Do not restore a real account yet.** Devices without the change "restored account" (#117, third pull request) stop
> syncing when an account was restored. Wait until that version is released and in use.
>
> **Tried once on a real instance**, the development one, with your own Google login ("Rehearsal", below). Still
> assumptions: the format of a daily backup file from the bucket, the time that big parts take, and a stop between two
> written parts.

## Before you start

1. `npm ci` in this folder, and choose how to sign in ("Sign in", below).
2. Download the backup file of the wanted day from the Cloud Storage bucket. `.json` and `.json.gz` both work. Keep it
   **outside the repository** (the script refuses it inside): it holds the pupils of **all** teachers.
3. Find the uid of the teacher in the console under Authentication.
4. Make a manual backup of the database as it is now.
5. Choose a quiet time. **No teacher can sync while the script runs**: at least 2 minutes, and about one more for every
   32 MB of the account. The app works on, and changes are sent afterwards.

       export RESTORE_DATABASE_URL='https://<name>.<region>.firebasedatabase.app'
       export GOOGLE_APPLICATION_CREDENTIALS='/path/outside/the/repo/key-or-login.json'

## Sign in

`GOOGLE_APPLICATION_CREDENTIALS` names one file, outside the repository. The script uses only that file and never looks
for another sign-in on this computer. It takes one of two kinds, and the "Target" line of every run says which.

**A service-account key**, as in `README.md`, "Set up, once". "Target" names its project.

**Your own Google login**, without a key to make and delete. Only `restore.mjs`,
`catalogue.mjs` and `switch.mjs` take it, the other scripts need a key.

1. `gcloud auth application-default login --disable-quota-project`, with a Google account which may **write** to the
   database: Owner, Editor or Firebase Realtime Database Admin of the project. A `check` that works proves reading only.
2. gcloud prints where it saved the login. On Linux and macOS:

       export GOOGLE_APPLICATION_CREDENTIALS="$HOME/.config/gcloud/application_default_credentials.json"

3. When the restore is finished, also after any `resume`: `gcloud auth application-default revoke`.

**This login reaches everything your Google account can in Google Cloud**, in all its projects, not this database alone.
Do not copy the file, and do not leave it: revoke it. "Target" says "your own Google login" and names no project, so the
database URL alone decides where the script writes: check it, and the word `PRODUCTION` or `development` before it.

## Steps

Every command below also needs `--env production`, or `--env development` for a database whose name ends in `-test` or
`-dev` (`README.md`, "Development or production"). The script stops if the database is of the other kind.

1. `node restore.mjs check <file> <uid>` writes nothing. Look at the last write of the account in the backup and at the
   numbers for each collection: how many rows are alive now, how many in the backup, how many will be deleted.
2. `node restore.mjs run <file> <uid>` shows the same, asks for the database name **and** the uid, and restores.
3. The last line has to say `config/sync/pushEnabled is now true` or `absent`. If it ends in any other
   way, read the next section **before** you use `run` again.
4. Delete the backup file from your computer.

The devices of the teacher follow within about 10 minutes, not at once.

What comes back is the account as it was in the backup, **plus what a device had not sent yet**. Changes that were sent
after the backup are undone. Rows that the backup has below a deleted parent, and grades whose criterion its rubric does
not have, are deleted: `check` counts them.

One exception: a rubric or a class that is deleted in the backup, while an evaluation there still uses it, comes back with
the evaluation and its grades. A deleted rubric or class keeps its content on the server for that. `check` does not count it
as a row of the backup. If the content is missing, the evaluation is deleted like the other rows below a deleted parent.

Not everything unsent is used as it is:

- A grade for an evaluation or a student that the backup does not have is not used. "What sync changed" on that device
  names what was deleted.
- A grade for a criterion that the backup does not have is set aside on that device, until the teacher deletes it.
- A class made after the backup comes back if a device has an unsent evaluation in it.

## After a stop

**Until the run is finished, no teacher can sync.** So after a lost connection, a crash or an error, go on at once.

To stop a run yourself after the two names are typed, press Ctrl-C **twice**: the first one only closes the input and
the script goes on. After the second it ends at once, without saying that writes are still off.

1. `node restore.mjs resume`, with the same `--env` as the run. It is safe in every state: it finishes a run that had written everything, and writes
   nothing otherwise.
2. Unless it ended with "The account is restored": `run` again with the same file and uid, **and the same `--min-epoch`**
   if you gave one. This is safe too. A half restore goes on or begins again, and a complete one is refused with "This
   backup was already restored": then nothing more is to do.

| Message | Meaning |
|---|---|
| "This run has not written everything yet" | Do step 2 |
| "There is no unfinished run" | The restore is complete, was given up, or never began. Step 2 is right for all three |
| "What is on the server is not what was written" | `resume --incomplete`, then step 2 |
| "Writes are OFF for all teachers" after a finished run | `pushEnabled` was `false` before, or somebody set it. Switch it on in the console when you are ready |
| `invalid_grant`, with your own Google login | The login expired or was revoked. Log in again (step 1 of "Sign in"), then do step 1 here. Ignore the SDK's advice to generate a new key |

To end the pause without finishing the restore: `node restore.mjs resume --incomplete`. The account stays **partly
restored**, so do step 2 soon. That has a price: teachers can write again, and what this one sends until step 2 is
**overwritten or deleted** by it.

**`--again` is not for a stop.** `run --again` restores a backup that was already restored completely. Everything the
teacher entered since is then **deleted or overwritten**. If such a run stops, go on with the two
steps **without** `--again`; a refusal with the date of the earlier restore means that the second one had not begun. The
script knows only the last complete restore of an account: any other backup file is not refused.

Never set `config/sync/pushEnabled` by hand during a run, and never edit `/maintenance`: `restore` knows what the
switch was before and how far the run came, `restored` which backup each account got last. Run **one at a time**, from
one computer.

If the teacher deletes the account during the run, the deletion wins: the script removes what is left and ends with a
message. If a deletion was there before, the script refuses.

## Rehearsal

2026-12-31, on the development database, with the script of `e32d0cad` and your own Google login. Invented data, 1.0 MB
in 4 parts, the largest 0.3 MB (12 grade scales, 212 grades, 301 students, 900 criterion grades). The backup file was an
export of the database made with the Firebase CLI. Devices: an Android emulator and the web app.

| What | Result |
|---|---|
| `check` | about 3 s |
| `run`, two complete runs | 128 s and 129 s: 120 s of it the wait, about 3 s the four parts |
| `run` stopped with Ctrl-C during the wait | `resume` refused with "This run has not written everything yet"; `run` again finished |
| The same backup a second time | refused with "This backup was already restored" |
| The emulator, after it was online again | restored within 10 s and 32 s |
| Changes sent after the backup | undone on the emulator and the web app |
| A grade not sent yet, in an evaluation of the backup | arrived, on the emulator and the web app |
| A grade not sent yet, in an evaluation made after the backup | not used; the emulator said the evaluation was deleted |

## An account that was emptied: `--min-epoch`

Each account has a number, the epoch, which every restore raises. A device that finds a **lower** one, or none, stops
syncing, keeps all its data and sends nothing. Signing out and in does not help it. Only a restore with an epoch above
all that its devices know ends that:

    node restore.mjs run <file> <uid> --min-epoch 100

`check` warns when this can be needed: the server has no epoch, a lower one than the backup, or a device of the backup
is missing. Choose a number clearly above every epoch in the backup and on the server. Then the devices that had
stopped go on by themselves. It restores the state of the backup: what was sent after it goes, also on the devices, and what was
not sent arrives, with the exceptions under "Steps". Without a backup of the account there is no repair; the data on the devices stays.

If this backup was already restored to the account, the script refuses it. An account that was emptied after a restore
therefore needs `--again` too: `run <file> <uid> --min-epoch 100 --again`.

## An account that was emptied by hand: accepted terms

The account also holds which version of the terms for students' data the teacher accepted, and when
(`/users/<uid>/meta/terms`, with `v` and `at`). Without it no device can make the first upload of an account. `run` brings
it back from the backup if the server has none, and never replaces one.

If you ever remove `/users/<uid>` in the console yourself and do not restore it with `run`, write `meta/terms` back, with
the **original** `v` and `at` from a backup or from a copy (`account.mjs copy`). If you have neither, leave it out and
never make one up. A device that already synchronises the account does not ask and cannot upload again by itself; only a
device that is newly set up for the account asks the teacher.

## A limit: `minWriteSchema`

The script refuses if a row it would write has a schema below `config/sync/minWriteSchema`. It counts **every** row of the
backup **and of the server**, so also old deleted rows that only the server still has: they are written again as deletions,
with the schema they had. "This backup is from before a migration" can therefore appear for a backup from after it.
A newer backup does not help then, and `minWriteSchema` must not be lowered for it: old devices could write again. The
script has to be changed first. Nothing was written, and no pause is left by this refusal if the run was new.

## Never

- **Never restore the whole instance in the console while the app syncs.** Devices cannot see that it happened, and old
  and new data get mixed.
- Never send, upload or commit a backup file or a part of it.

## What the script does

1. Reads the backup and the account, builds everything it will write and checks it. Nothing is paused if a row cannot be
   written, or is from before a migration (`minWriteSchema`).
2. Switches writes off and makes the record `/maintenance/restore`, in one write. Waits 2 minutes for devices that are
   still sending, and reads the account again.
3. Writes each row with a revision above both sides: the content of the backup, or a deletion if the backup does not
   have it. At most 500 rows and 4 MB at a time. The new epoch comes with the last rows, and with it the accepted terms of the
   backup if the server has none.
4. Reads the account back and compares.
5. Sets `pushEnabled` as it was, tells the devices and notes the restore in `/maintenance/restored/<uid>` (checksum of the
   backup, epoch, time), all in one write. Then removes the record.

It prints numbers and ids, never names.

The note `/maintenance/restored/<uid>` stays until the next restore, also if the teacher deletes the account later: it
holds the uid, but no data. Remove it by hand in the console after such a deletion.

## Try it on the emulator

Start the emulator as in `README.md`. In a second terminal, in `firebase/review/`:

    fixture=../../core/domain/src/jvmTest/resources/sync/restore
    curl -s -X PUT 'http://127.0.0.1:9000/users/demo.json?ns=demo-gradingscale' -H 'Authorization: Bearer owner' -d @$fixture/current.json > /dev/null
    node -e 'console.log(JSON.stringify({ users: { demo: JSON.parse(require("fs").readFileSync(process.argv[1])) } }))' $fixture/backup.json > /tmp/backup.json
    export FIREBASE_DATABASE_EMULATOR_HOST=127.0.0.1:9000
    export RESTORE_DATABASE_URL='http://127.0.0.1:9000?ns=demo-gradingscale'
    node restore.mjs run /tmp/backup.json demo

There the script does not wait. Unset `FIREBASE_DATABASE_EMULATOR_HOST` afterwards.
