// The steps of a restore that write. A record on the server, made with the pause and removed last, says how far a run
// came, so that a stop at any moment can be told from an owner who switched writes off on purpose.
import { digestOf, planOf, SERVER_TIME } from './restorePlan.mjs';
import { commit, isBeingDeleted, notePath, PUSH_ENABLED, readAccount, readSwitch, readTerms, RECORD, switchAsBefore, switchName, termsPath } from './restoreServer.mjs';
import { Stop } from './review.mjs';

/** Why: a device that asked for the switch before the pause may still be in its round. */
export const PAUSE_MS = 120_000;
/** Half of the 64 MB per minute that Firebase allows. */
const BYTES_PER_MS = (32 * 1024 * 1024) / 60_000;

/** True if the teachers can sync again. */
export async function reportSwitch({ db, say }) {
  const value = await readSwitch(db);
  say(`${PUSH_ENABLED} is now ${switchName(value)}.`);
  if (value !== false) return true;
  say('Writes are OFF for all teachers. They were off before the restore, or somebody switched them off. Switch them on in the console when you are ready.');
  return false;
}

/** The teacher deleted the account meanwhile. A part that arrived after the deletion has brought names back. */
async function cleanUpDeleted(session, record) {
  const { db } = session;
  await commit(db, { [`users/${record.uid}`]: null });
  // After the release the switch is the owner's again.
  await commit(db, { [RECORD]: null, [notePath(record.uid)]: null, ...(record.phase === 'released' ? {} : switchAsBefore(record)) });
  await reportSwitch(session);
  throw new Stop('The teacher has deleted this account. Nothing is restored, and what was left of the account is removed.');
}

export async function stopIfDeleted(session, record) {
  if (await isBeingDeleted(session.db, record.uid)) await cleanUpDeleted(session, record);
}

async function pause({ db }, record) {
  await commit(db, { [PUSH_ENABLED]: false, [RECORD]: record });
}

/** Only revisions can have changed since the first plan, so this fails almost never. */
async function planAgain(session, record, backup, isOurPause) {
  try {
    const { minWriteSchema, ...current } = await readAccount(session.db, record.uid);
    return planOf({ uid: record.uid, backup, current, minWriteSchema, minEpoch: record.minEpoch, maxRows: session.maxRows });
  } catch (error) {
    if (isOurPause) {
      await commit(session.db, { ...switchAsBefore(record), [RECORD]: null });
      session.say('Nothing was written, and the pause has ended.');
    }
    throw error;
  }
}

/**
 * Without the acceptance the teacher would be asked again, or an emptied account could not sync. As it was, and read right
 * before the write: the pause does not keep the teacher from accepting a newer version meanwhile, and that one stays.
 */
async function missingTerms(db, uid, backup) {
  const { terms } = backup.meta;
  if (terms === undefined || (await readTerms(db, uid)) !== null) return {};
  return { [termsPath(uid)]: terms };
}

async function writeParts(session, record, backup, plan) {
  const { db, say, wait } = session;
  let readyAt = 0;
  for (const [index, part] of plan.parts.entries()) {
    const early = readyAt - Date.now();
    if (early > 0) await wait(early);
    readyAt = Date.now() + part.bytes / BYTES_PER_MS;
    const isLast = index === plan.parts.length - 1;
    // With the last rows, so that no device sees the new epoch before all of them.
    const end = { [`users/${record.uid}/meta/epoch`]: plan.epoch, [`${RECORD}/phase`]: 'written', [`${RECORD}/digest`]: plan.digest };
    const terms = isLast ? await missingTerms(db, record.uid, backup) : {};
    await stopIfDeleted(session, record);
    await commit(db, { ...part.values, ...(isLast ? { ...end, ...terms } : {}) });
    await stopIfDeleted(session, record);
    say(`Part ${index + 1} of ${plan.parts.length} written.`);
  }
}

/** For a record in the phase 'writing', new or left by a stopped run. True if the teachers can sync again. */
export async function restore(session, record, backup, isOurPause) {
  await pause(session, record);
  session.say('Writes are off for all teachers. Waiting for devices that are still sending.');
  await session.wait(PAUSE_MS);
  const plan = await planAgain(session, record, backup, isOurPause);
  await writeParts(session, record, backup, plan);
  return finish(session, { ...record, phase: 'written', digest: plan.digest });
}

/** Returns the epoch that is on the server. */
async function requireAllWritten({ db }, record) {
  const { rows, meta } = await readAccount(db, record.uid);
  if (digestOf(rows, meta.epoch) === record.digest) return meta.epoch;
  throw new Stop('What is on the server is not what was written. "resume --incomplete" ends the pause; then run the restore again.');
}

/** For a record in the phase 'written': no row is written any more. */
export async function finish(session, record) {
  await stopIfDeleted(session, record);
  const epoch = await requireAllWritten(session, record);
  // The one ring: during the pause it would only send devices into their wait of ten minutes.
  const ring = { [`users/${record.uid}/meta/lastWrite`]: SERVER_TIME };
  // With the end of the pause: from here on the teachers write, and a second restore would undo it.
  const note = { [notePath(record.uid)]: { fileHash: record.fileHash, epoch, at: SERVER_TIME } };
  await commit(session.db, { ...switchAsBefore(record), ...ring, ...note, [`${RECORD}/phase`]: 'released' });
  await removeRecord(session, { ...record, phase: 'released' });
  session.say('The account is restored. Its devices follow within about 10 minutes.');
  return reportSwitch(session);
}

/** On demand only: the account stays as the stopped run left it. No note of an earlier restore is true any more. */
export async function giveUp(session, record) {
  await stopIfDeleted(session, record);
  const ended = { [`${RECORD}/phase`]: 'released', [`${RECORD}/incomplete`]: true };
  await commit(session.db, { ...switchAsBefore(record), ...ended, [notePath(record.uid)]: null });
  await removeRecord(session, { ...record, phase: 'released' });
  session.say('The pause has ended. The account may be PARTLY restored: run the restore again soon.');
  return reportSwitch(session);
}

/** For a record in the phase 'released': teachers have been writing since, so only the record goes. */
export async function forget(session, record) {
  await removeRecord(session, record);
  session.say(record.incomplete
    ? 'The pause had already ended without a complete restore. Only the record was removed: run the restore again.'
    : 'The restore had already finished. Only its record was removed.');
  return reportSwitch(session);
}

/** The ring of `finish` can have hit an account that was deleted a moment before. */
async function removeRecord(session, record) {
  await stopIfDeleted(session, record);
  await commit(session.db, { [RECORD]: null });
}

export const newRecord = (uid, fileHash, switchNow, minEpoch) => ({
  uid,
  fileHash,
  pushEnabledBefore: switchName(switchNow),
  phase: 'writing',
  ...(minEpoch === undefined ? {} : { minEpoch }),
});
