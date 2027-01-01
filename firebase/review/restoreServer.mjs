// What a restore reads and writes on the server. Past the rules, so nothing but the rules' own readers may rely on it.
import { abandon, answered } from './database.mjs';
import { Stop } from './review.mjs';
import { printable } from './show.mjs';

/** Longer than for the review: a part has megabytes. */
const TIME_LIMIT_MS = 120_000;
export const RECORD = 'maintenance/restore';
/** Of the last complete restore of an account. It outlives the record, so that the same backup is not restored twice. */
export const notePath = (uid) => `maintenance/restored/${uid}`;
export const termsPath = (uid) => `users/${uid}/meta/terms`;
export const PUSH_ENABLED = 'config/sync/pushEnabled';

const PHASES = ['writing', 'written', 'released'];
const SWITCH_VALUES = { absent: null, true: true, false: false };

/** Not `run`: only `resume` ends the pause without the backup file, and it tells how far the stopped run came. */
export const abandonRestore = (why) => abandon(why, 'go on with "node restore.mjs resume" and the same --env');

const within = (operation) => answered(operation, TIME_LIMIT_MS, abandonRestore);

/** One write: all of it arrives or nothing. */
export const commit = (db, values) => within(db.ref().update(values));

const valueAt = async (db, path) => (await within(db.ref(path).get())).val();

export const readSwitch = (db) => valueAt(db, PUSH_ENABLED);

/** The teacher's own deletion: from then on nothing of the account may be written. */
export const isBeingDeleted = async (db, uid) => (await valueAt(db, `accountState/${uid}/deleting`)) !== null;

export async function readRecord(db) {
  const record = await valueAt(db, RECORD);
  if (record === null) return null;
  const readable = typeof record.uid === 'string' && Object.hasOwn(SWITCH_VALUES, record.pushEnabledBefore) && PHASES.includes(record.phase);
  if (!readable) throw new Stop(`/${RECORD} is damaged. Look at it and at ${PUSH_ENABLED} in the console.`);
  return record;
}

export const readNote = (db, uid) => valueAt(db, notePath(uid));

export async function readAccount(db, uid) {
  const rows = (await valueAt(db, `users/${uid}/rows`)) ?? {};
  const meta = (await valueAt(db, `users/${uid}/meta`)) ?? {};
  return { rows, meta, minWriteSchema: await valueAt(db, 'config/sync/minWriteSchema') };
}

/** The accepted terms for students' data, or null. */
export const readTerms = (db, uid) => valueAt(db, termsPath(uid));

/** The switch as text, because the database cannot store "was not there". */
export function switchName(value) {
  const name = value === null ? 'absent' : String(value);
  if (!Object.hasOwn(SWITCH_VALUES, name) || SWITCH_VALUES[name] !== value) throw new Stop(`${PUSH_ENABLED} is ${printable(value)}, neither true nor false: put it right first.`);
  return name;
}

/** Always from the record: what the switch says now is the pause itself. */
export const switchAsBefore = (record) => ({ [PUSH_ENABLED]: SWITCH_VALUES[record.pushEnabledBefore] });
