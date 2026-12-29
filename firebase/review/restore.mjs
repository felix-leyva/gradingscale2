// The owner's command line that restores one teacher's account from a database backup. See RESTORE.md.
import { realpathSync } from 'node:fs';
import { setTimeout as sleep } from 'node:timers/promises';
import { fileURLToPath } from 'node:url';
import { isDeepStrictEqual } from 'node:util';
import { connect, targetFrom } from './database.mjs';
import { readBackup } from './restoreFile.mjs';
import { planOf } from './restorePlan.mjs';
import { abandonRestore, isBeingDeleted, PUSH_ENABLED, readAccount, readRecord, readSwitch, switchName } from './restoreServer.mjs';
import { finish, forget, giveUp, newRecord, reportSwitch, restore } from './restoreSteps.mjs';
import { recordText, sayPlan } from './restoreText.mjs';
import { confirmation, keyIn, Stop, terminal } from './review.mjs';
import { printable } from './show.mjs';

const USAGE = `Usage: node restore.mjs check <backup file> <uid>
       node restore.mjs run <backup file> <uid> [--min-epoch <number>]
       node restore.mjs resume [--incomplete]`;
const UID = /^[^.#$[\]/\x00-\x1f\x7f]{1,128}$/;

async function planNow({ db, say }, uid, backup, minEpoch) {
  const { minWriteSchema, ...current } = await readAccount(db, uid);
  const plan = planOf({ uid, backup, current, minWriteSchema, minEpoch });
  sayPlan(say, plan, backup, current, minEpoch);
}

/** Writes nothing. */
async function check(session, { file, uid }) {
  const { db, say } = session;
  const { account } = readBackup(file, uid);
  say(`Unfinished run: ${recordText(await readRecord(db))}`);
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
async function requireUnchanged(db, found) {
  if (!isDeepStrictEqual(await readRecord(db), found)) throw new Stop('Another run has worked meanwhile. This one wrote nothing.');
}

async function refuseDeleted(db, uid) {
  if (await isBeingDeleted(db, uid)) throw new Stop('The teacher is deleting this account. Nothing was written.');
}

async function begin(session, { uid, minEpoch }, { hash, account }) {
  const { db, confirm } = session;
  await refuseDeleted(db, uid);
  switchName(await readSwitch(db));
  await planNow(session, uid, account, minEpoch);
  await confirm(uid);
  await requireUnchanged(db, null);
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
  await requireUnchanged(db, found);
  if (!writesRows) return goOn(session, found);
  return restore(session, { ...found, ...(minEpoch === undefined ? {} : { minEpoch }) }, backup.account, false);
}

/** Not for rows that are still to be written, unless the account is deleted: `finish` cleans up then. */
const goOn = (session, record) => (record.phase === 'released' ? forget(session, record) : finish(session, record));

/** The server cannot tell these cases apart any more. Only the output of the stopped run can. */
const NO_RECORD = `There is no unfinished run, and this call wrote nothing.
- If you ended the run with "resume --incomplete", the account can be PARTLY restored: use "run".
- Otherwise, if the run before printed "Part n of n written", or "phase written" or "phase released", the restore is complete: do NOT use "run" again.
- If it wrote no part, nothing was restored: use "run".`;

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
    throw new Stop('This run has not written everything yet: use "run" again with the same file. "resume --incomplete" ends the pause and leaves the account PARTLY restored.');
  }
  const givesUp = incomplete && record.phase !== 'released';
  if (givesUp && !deleted) say('WARNING: the account may stay PARTLY restored.');
  await confirm();
  await requireUnchanged(db, record);
  return givesUp ? giveUp(session, record) : goOn(session, record);
}

export const commands = { check, run, resume };

function epochFrom(text) {
  const epoch = Number(text);
  if (!/^\d+$/.test(text) || !Number.isSafeInteger(epoch + 1) || epoch < 1) throw new Stop(USAGE);
  return epoch;
}

export function argumentsFrom([command, ...rest]) {
  if (command === 'resume') {
    if (rest.length > 1 || (rest.length === 1 && rest[0] !== '--incomplete')) throw new Stop(USAGE);
    return { command, options: { incomplete: rest.length === 1 } };
  }
  const [file, uid, flag, epoch, ...more] = rest;
  const hasEpoch = command === 'run' && flag === '--min-epoch' && epoch !== undefined;
  if (!['check', 'run'].includes(command) || !file || !UID.test(uid ?? '') || (flag !== undefined && !hasEpoch) || more.length > 0) throw new Stop(USAGE);
  return { command, options: { file, uid, ...(hasEpoch ? { minEpoch: epochFrom(epoch) } : {}) } };
}

function targetOrUsage(env) {
  try {
    return targetFrom(env, 'RESTORE_DATABASE_URL');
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
const RESUME_FIRST = `${STILL_OFF} start with "node restore.mjs resume", not with "run", and ${SEE}\n`;

const isPaused = async (db) => {
  const record = await readRecord(db).catch(() => ({ phase: 'unknown' }));
  return record !== null && record.phase !== 'released';
};

async function main(args, env) {
  const { command, options } = argumentsFrom(args);
  const target = targetOrUsage(env);
  const key = target.emulator ? null : keyIn(target.keyPath);
  const io = terminal();
  io.say(`Target: ${target.url} (${target.emulator ? `EMULATOR ${target.emulator}` : `project ${printable(key.project_id)}`})`);
  const { db, close } = connect(target, key, { giveUp: abandonRestore });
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
