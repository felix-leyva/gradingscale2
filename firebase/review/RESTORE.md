# Restore one teacher from a database backup

`restore.mjs` puts one account back to the state of a backup, while all others stay as they are. It runs on your own
computer with the key of `README.md`.

> **Do not restore a real account yet.** Devices without the change "restored account" (#117, third pull request) stop
> syncing when an account was restored. Wait until that version is released and in use.
>
> **Not yet tried on a real instance.** Until the rehearsal of #117 is written down here, the format of a real backup
> file and the time that big parts take are assumptions.

## Before you start

1. `npm ci` in this folder, and the key outside the repository (`README.md`, "Set up, once").
2. Download the backup file of the wanted day from the Cloud Storage bucket. `.json` and `.json.gz` both work. Keep it
   **outside the repository** (the script refuses it inside): it holds the pupils of **all** teachers.
3. Find the uid of the teacher in the console under Authentication.
4. Make a manual backup of the database as it is now.
5. Choose a quiet time. **No teacher can sync while the script runs**: at least 2 minutes, and about one more for every
   32 MB of the account. The app works on, and changes are sent afterwards.

       export RESTORE_DATABASE_URL='https://<name>.<region>.firebasedatabase.app'
       export GOOGLE_APPLICATION_CREDENTIALS='/path/outside/the/repo/key.json'

## Steps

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

## After a stop

**Until the run is finished, no teacher can sync.** So after a lost connection, a crash or an error, go on at once.

**The first step is always `node restore.mjs resume`**, not `run`. It is safe in every state: it finishes a run that had
written everything, and writes nothing otherwise. A `run` after a restore that had ended would restore a **second** time and
delete what the teacher entered since. Then:

| Situation | Do |
|---|---|
| `resume` ends with "The account is restored" or "had already finished" | Nothing more. The restore is complete |
| `resume` says "This run has not written everything yet" | `run` again with the same file and uid. It goes on from what is there |
| `resume` says "There is no unfinished run", and an earlier call printed "Part n of n written" (the same number twice), "phase written" or "phase released" | Nothing more. The restore is complete: **do not use `run` again** |
| "There is no unfinished run", after you had used `resume --incomplete` | `run`, whatever was printed: the account can be partly restored |
| "There is no unfinished run", and no part was written | `run`. Nothing was restored yet |
| "There is no unfinished run", and the output of the stopped run is gone | Treat the restore as complete. Look at the account with the teacher before you decide on another `run` |
| The restore is not to be finished | `node restore.mjs resume --incomplete` only ends the pause. The account stays **partly restored**: run the restore again soon |
| "What is on the server is not what was written" | `resume --incomplete`, then `run` again |
| "Writes are OFF for all teachers" after a finished run | `pushEnabled` was `false` before, or somebody set it. Switch it on in the console when you are ready |

Never set `config/sync/pushEnabled` by hand during a run, and never edit `/maintenance/restore`: this record knows what
the switch was before and how far the run came. Run **one at a time**, from one computer.

If the teacher deletes the account during the run, the deletion wins: the script removes what is left and ends with a
message. If a deletion was there before, the script refuses.

## An account that was emptied: `--min-epoch`

Each account has a number, the epoch, which every restore raises. A device that finds a **lower** one, or none, stops
syncing, keeps all its data and sends nothing. Signing out and in does not help it. Only a restore with an epoch above
all that its devices know ends that:

    node restore.mjs run <file> <uid> --min-epoch 100

`check` warns when this can be needed: the server has no epoch, a lower one than the backup, or a device of the backup
is missing. Choose a number clearly above every epoch in the backup and on the server. Then the devices that had
stopped go on by themselves. It restores the state of the backup: what was sent after it goes, also on the devices, and what was
not sent arrives. Without a backup of the account there is no repair; the data on the devices stays.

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
   have it. At most 500 rows and 4 MB at a time. The new epoch comes with the last rows.
4. Reads the account back and compares.
5. Sets `pushEnabled` as it was, tells the devices, and removes the record.

It prints numbers and ids, never names.

## Try it on the emulator

Start the emulator as in `README.md`. In a second terminal, in `firebase/review/`:

    fixture=../../core/domain/src/jvmTest/resources/sync/restore
    curl -s -X PUT 'http://127.0.0.1:9000/users/demo.json?ns=demo-gradingscale' -H 'Authorization: Bearer owner' -d @$fixture/current.json > /dev/null
    node -e 'console.log(JSON.stringify({ users: { demo: JSON.parse(require("fs").readFileSync(process.argv[1])) } }))' $fixture/backup.json > /tmp/backup.json
    export FIREBASE_DATABASE_EMULATOR_HOST=127.0.0.1:9000
    export RESTORE_DATABASE_URL='http://127.0.0.1:9000?ns=demo-gradingscale'
    node restore.mjs run /tmp/backup.json demo

There the script does not wait. Unset `FIREBASE_DATABASE_EMULATOR_HOST` afterwards.
