// The owner's command line that restores one teacher's account from a database backup. See RESTORE.md.
import { realpathSync } from 'node:fs';
import { setTimeout as sleep } from 'node:timers/promises';
import { fileURLToPath } from 'node:url';
import { isDeepStrictEqual } from 'node:util';
import { connect, targetFrom } from './database.mjs';
import { environmentFrom, shownDatabase } from './environment.mjs';
import { credentialIn } from './restoreCredential.mjs';
import { readBackup } from './restoreFile.mjs';
import { planOf } from './restorePlan.mjs';
import { abandonRestore, isBeingDeleted, PUSH_ENABLED, readAccount, readNote, readRecord, readSwitch, switchName } from './restoreServer.mjs';
import { finish, forget, giveUp, newRecord, reportSwitch, restore } from './restoreSteps.mjs';
import { noteText, recordText, sayPlan } from './restoreText.mjs';
import { confirmation, Stop, terminal } from './review.mjs';
import { date, printable } from './show.mjs';

const USAGE = `Usage: node restore.mjs check <backup file> <uid>
       node restore.mjs run <backup file> <uid> [--min-epoch <number>] [--again]
       node restore.mjs resume [--incomplete]
       Each with --env development|production`;
const UID = /^[^.#$[\]/\x00-\x1f\x7f]{1,128}$/;

async function planNow({ db, say }, uid, backup, minEpoch) {
  const { minWriteSchema, ...current } = await readAccount(db, uid);
  const plan = planOf({ uid, backup, current, minWriteSchema, minEpoch });
  sayPlan(say, plan, backup, current, minEpoch);
}

/** Writes nothing. */
async function check(session, { file, uid }) {
  const { db, say } = session;
  const { hash, account } = readBackup(file, uid);
  say(`Unfinished run: ${recordText(await readRecord(db))}`);
  say(`Last complete restore: ${noteText(await readNote(db, uid), hash)}`);
  say(`${PUSH_ENABLED}: ${printable(await readSwitch(db))}`);
  say(`Deletion by the teacher: ${(await isBeingDeleted(db, uid)) ? 'YES, the account cannot be restored' : 'no'}`);
  await planNow(session, uid, account);
  return true;
}

function requireSameRun(record, uid, hash) {
  if (record.uid === uid && record.fileHash === hash) return;
  throw new Stop(`An unfinished run is of another account or another file: ${recordText(record)}. Finish that one first, or end it with "resume".`);
}

const highest = (...epochs) => epochs.filter((epoch) => epoch !== undefined).sort((a, b) => b - a)[0];

/** The person may have taken long to answer, and a restore that finished meanwhile must not be written over. */
async function requireUnchanged(read, found) {
  if (!isDeepStrictEqual(await read(), found)) throw new Stop('Another run has worked meanwhile. This one wrote nothing.');
}

async function refuseDeleted(db, uid) {
  if (await isBeingDeleted(db, uid)) throw new Stop('The teacher is deleting this account. Nothing was written.');
}

/** Else a stop after the end of a restore would lead to a second one, over what the teacher entered since. */
function refuseSecond(say, note, hash, again) {
  if (note?.fileHash !== hash) return;
  const restored = `This backup was already restored to this account on ${date(note.at)}`;
  if (!again) throw new Stop(`${restored}. Nothing was written, and nothing more is to do. "--again" restores it a second time: everything the teacher entered since is then deleted or overwritten.`);
  say(`WARNING: ${restored}. Everything the teacher entered since will be deleted or overwritten.`);
}

async function begin(session, { uid, minEpoch, again }, { hash, account }) {
  const { db, say, confirm } = session;
  await refuseDeleted(db, uid);
  const note = await readNote(db, uid);
  refuseSecond(say, note, hash, again);
  switchName(await readSwitch(db));
  await planNow(session, uid, account, minEpoch);
  await confirm(uid);
  await requireUnchanged(() => readRecord(db), null);
  await requireUnchanged(() => readNote(db, uid), note);
  await refuseDeleted(db, uid);
  return restore(session, newRecord(uid, hash, await readSwitch(db), minEpoch), account, true);
}

async function run(session, options) {
  const { db, say, confirm } = session;
  const { uid } = options;
  const backup = readBackup(options.file, uid);
  const found = await readRecord(db);
  if (!found) return begin(session, options, backup);
  requireSameRun(found, uid, backup.hash);
  say(`Going on with an unfinished run: ${recordText(found)}`);
  const writesRows = found.phase === 'writing' && !(await isBeingDeleted(db, uid));
  const minEpoch = highest(options.minEpoch, found.minEpoch);
  if (writesRows) await planNow(session, uid, backup.account, minEpoch);
  await confirm(uid);
  await requireUnchanged(() => readRecord(db), found);
  if (!writesRows) return goOn(session, found);
  return restore(session, { ...found, ...(minEpoch === undefined ? {} : { minEpoch }) }, backup.account, false);
}

/** Not for rows that are still to be written, unless the account is deleted: `finish` cleans up then. */
const goOn = (session, record) => (record.phase === 'released' ? forget(session, record) : finish(session, record));

const NO_RECORD = `There is no unfinished run, and this call wrote nothing.
If you do not know whether the restore was completed, use "run" with the same file, and the same --min-epoch if you gave one: it refuses if this backup was already restored.`;

async function resume(session, { incomplete }) {
  const { db, say, confirm } = session;
  const record = await readRecord(db);
  if (!record) {
    say(NO_RECORD);
    return reportSwitch(session);
  }
  say(`Unfinished run: ${recordText(record)}`);
  const deleted = await isBeingDeleted(db, record.uid);
  if (record.phase === 'writing' && !incomplete && !deleted) {
    throw new Stop('This run has not written everything yet: use "run" again with the same file and uid. "resume --incomplete" ends the pause and leaves the account PARTLY restored.');
  }
  const givesUp = incomplete && record.phase !== 'released';
  if (givesUp && !deleted) say('WARNING: the account may stay PARTLY restored.');
  await confirm();
  await requireUnchanged(() => readRecord(db), record);
  return givesUp ? giveUp(session, record) : goOn(session, record);
}

export const commands = { check, run, resume };

function epochFrom(text) {
  const epoch = Number(text);
  if (!/^\d+$/.test(text) || !Number.isSafeInteger(epoch + 1) || epoch < 1) throw new Stop(USAGE);
  return epoch;
}

function runFlags(flags) {
  const options = {};
  const left = [...flags];
  while (left.length > 0) {
    const flag = left.shift();
    if (flag === '--again' && !options.again) options.again = true;
    else if (flag === '--min-epoch' && options.minEpoch === undefined) options.minEpoch = epochFrom(left.shift() ?? '');
    else throw new Stop(USAGE);
  }
  return options;
}

export function argumentsFrom([command, ...rest]) {
  if (command === 'resume') {
    if (rest.length > 1 || (rest.length === 1 && rest[0] !== '--incomplete')) throw new Stop(USAGE);
    return { command, options: { incomplete: rest.length === 1 } };
  }
  const [file, uid, ...flags] = rest;
  if (!['check', 'run'].includes(command) || !file || !UID.test(uid ?? '') || (command === 'check' && flags.length > 0)) throw new Stop(USAGE);
  return { command, options: { file, uid, ...runFlags(flags) } };
}

function targetOrUsage(env, environment) {
  try {
    return targetFrom(env, 'RESTORE_DATABASE_URL', environment);
  } catch (error) {
    throw new Stop(`${error.message}\n${USAGE}`);
  }
}

/** The database name, and the uid if a command writes rows of a person who was named on the command line. */
export const confirmBoth = (name, ask) => async (uid) => {
  await confirmation(name, ask)();
  if (uid !== undefined) await confirmation(uid, ask)();
};

/** An unexpected message can quote a value, so only its kind is printed. */
const failure = (error) => (error instanceof Stop ? error.message : `Failed: ${error.code ?? error.name}.`);

const STILL_OFF = 'Writes of ALL teachers can still be off. Do not leave it so:';
const SEE = 'see "After a stop" in RESTORE.md.';
/** After a stop of unknown cause; a `Stop` has said itself what to do. */
const RESUME_FIRST = `${STILL_OFF} start with "node restore.mjs resume" and the same --env, and ${SEE}\n`;

const isPaused = async (db) => {
  const record = await readRecord(db).catch(() => ({ phase: 'unknown' }));
  return record !== null && record.phase !== 'released';
};

async function main(args, env) {
  const { environment, rest } = environmentFrom(args);
  const { command, options } = argumentsFrom(rest);
  const target = targetOrUsage(env, environment);
  const signIn = target.emulator ? null : credentialIn(target.keyPath);
  const io = terminal();
  io.say(`Target: ${shownDatabase(target.url)} (${target.emulator ? `EMULATOR ${target.emulator}` : signIn.whose})`);
  const { db, close } = connect(target, null, { credential: signIn?.credential, giveUp: abandonRestore });
  // No device syncs with the emulator, so there is nothing to wait for.
  const wait = (ms) => sleep(target.emulator ? Math.min(ms, 500) : ms);
  // Also when the connection is lost, which ends the process on the spot.
  let answeredBack = false;
  process.once('exit', () => answeredBack || process.stderr.write(RESUME_FIRST));
  try {
    process.exitCode = (await commands[command]({ db, ...io, wait, confirm: confirmBoth(target.name, io.ask) }, options)) ? 0 : 1;
  } catch (error) {
    process.stderr.write(`${failure(error)}\n`);
    process.exitCode = 1;
    if (await isPaused(db)) process.stderr.write(error instanceof Stop ? `${STILL_OFF} ${SEE}\n` : RESUME_FIRST);
  } finally {
    answeredBack = true;
    io.close();
    await close();
  }
}

if (process.argv[1] && realpathSync(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main(process.argv.slice(2), process.env).catch((error) => {
    process.stderr.write(`${failure(error)}\n`);
    process.exitCode = 1;
  });
}
