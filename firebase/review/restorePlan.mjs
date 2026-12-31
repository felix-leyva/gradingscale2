// Everything a restore writes, worked out before anything is written. Pure: no database, no clock.
import { createHash } from 'node:crypto';
import { Stop } from './review.mjs';
import { collectionOf, COLLECTION_NAMES, envelopeProblem, gradableCriteria, hasKeptContent, isAlive, isRowKey, parentsOf, rowProblem } from './restoreRows.mjs';

/** Why: a device asks again with a bigger page when a whole page has one server time, and a part has one. */
export const MAX_ROWS = 500;
/** Why: Firebase takes 16 MB per write. A row above this goes alone. */
export const MAX_PART_BYTES = 4 * 1024 * 1024;
export const MAX_ROW_BYTES = 10 * 1024 * 1024;
export const SERVER_TIME = { '.sv': 'timestamp' };

/** Ids only, and a key that is no row key could be anything, also a name. */
function refuseRow(side, key, problem) {
  throw new Stop(`A row ${side} cannot be restored: ${problem} (${isRowKey(key) ? key : 'unknown key'}).`);
}

function checkRows(rows, side, problemOf) {
  for (const [key, row] of Object.entries(rows)) {
    const problem = problemOf(key, row);
    if (problem !== null) refuseRow(side, key, problem);
  }
}

/**
 * Deleted rubrics and classes that a living evaluation needs. The devices would bring them back from their content, so
 * the restore does: else it would delete an evaluation with its grades. Only if both parents of the evaluation can live.
 */
function returning(rows) {
  const canLive = (key) => isAlive(rows[key]) || hasKeptContent(rows[key]);
  const needed = Object.values(rows)
    .filter((row) => row.c === 'evaluations' && isAlive(row) && parentsOf(row).every(canLive))
    .flatMap(parentsOf);
  return new Set(needed.filter((key) => !isAlive(rows[key])));
}

/**
 * The keys that will be alive. A daily backup can catch the moment between a parent's deletion and its children's, and
 * a rubric without a criterion that still has grades. Below a parent that does not come back (`returning`), every device
 * would delete such rows again.
 */
export function survivors(rows) {
  const alive = new Set();
  const back = returning(rows);
  const criteriaOf = new Map();
  const hasCriterion = (row) => {
    const rubricKey = rows[row.p2].p1;
    if (!criteriaOf.has(rubricKey)) criteriaOf.set(rubricKey, gradableCriteria(rows[rubricKey]));
    return criteriaOf.get(rubricKey)?.has(row.v.criterionId) ?? true;
  };
  for (const [key, row] of parentsFirst(Object.entries(rows))) {
    if (!(isAlive(row) || back.has(key)) || !parentsOf(row).every((parent) => alive.has(parent))) continue;
    if (row.c === 'criterionGrades' && !hasCriterion(row)) continue;
    alive.add(key);
  }
  return alive;
}

const rank = ([key]) => COLLECTION_NAMES.indexOf(collectionOf(key));
const byKey = ([a], [b]) => (a < b ? -1 : 1);
const parentsFirst = (entries) => entries.toSorted((a, b) => rank(a) - rank(b) || byKey(a, b));
const childrenFirst = (entries) => entries.toSorted((a, b) => rank(b) - rank(a) || byKey(a, b));

/** A rubric or a class keeps its content, so that a device that still needs it can bring it back. */
const tombstone = (row, rev) => ({
  c: row.c, s: row.s, rev, updatedAt: SERVER_TIME, deletedAt: SERVER_TIME, by: 'restore', ...(hasKeptContent(row) ? { v: row.v } : {}),
});

const living = ({ deletedAt, ...row }, rev) => ({ ...row, rev, updatedAt: SERVER_TIME, by: 'restore' });

/**
 * Why this order: after every part the account is complete in itself, because a device that sees it half restored must
 * not delete or set aside anything on its own. Tombstones of criterion grades go first, before a rubric without their criterion.
 */
function orderedRows(backup, current) {
  const alive = survivors(backup);
  const keys = [...new Set([...Object.keys(backup), ...Object.keys(current)])];
  const rows = keys.map((key) => {
    const rev = Math.max(backup[key]?.rev ?? 0, current[key]?.rev ?? 0) + 1;
    return [key, alive.has(key) ? living(backup[key], rev) : tombstone(backup[key] ?? current[key], rev)];
  });
  const deleted = childrenFirst(rows.filter(([, row]) => !isAlive(row)));
  const isGrade = ([key]) => collectionOf(key) === 'criterionGrades';
  return [...deleted.filter(isGrade), ...parentsFirst(rows.filter(([, row]) => isAlive(row))), ...deleted.filter((entry) => !isGrade(entry))];
}

const sizeOf = (path, row) => Buffer.byteLength(JSON.stringify(path)) + Buffer.byteLength(JSON.stringify(row)) + 2;

/** `values` is a multi-path update from the root. */
export function partsOf(rows, uid, maxRows = MAX_ROWS) {
  const parts = [];
  for (const [key, row] of rows) {
    const path = `users/${uid}/rows/${key}`;
    const bytes = sizeOf(path, row);
    if (bytes > MAX_ROW_BYTES) refuseRow('of the backup', key, 'it is over 10 MB');
    const last = parts.at(-1);
    if (last && last.count < maxRows && last.bytes + bytes <= MAX_PART_BYTES) {
      last.values[path] = row;
      last.count += 1;
      last.bytes += bytes;
    } else {
      parts.push({ values: { [path]: row }, count: 1, bytes });
    }
  }
  return parts;
}

const epochsIn = (meta) => [meta.epoch, ...Object.values(meta.acks ?? {}).map((ack) => ack?.epoch)].filter(Number.isSafeInteger);

/** Above every epoch any device can be shown to know, or devices would stop for good instead of downloading. */
export const nextEpoch = (current, backup, minEpoch = 1) => Math.max(0, minEpoch - 1, ...epochsIn(current), ...epochsIn(backup)) + 1;

/** Acks are never removed one by one, so one that is gone means: wiped and begun again. */
export function mayKnowHigherEpoch(current, backup) {
  if (!Number.isSafeInteger(current.epoch) || current.epoch < (backup.epoch ?? 0)) return true;
  return Object.keys(backup.acks ?? {}).some((device) => !Object.hasOwn(current.acks ?? {}, device));
}

function countsOf(backup, current, planned) {
  const after = new Map(planned);
  return COLLECTION_NAMES.map((collection) => {
    const aliveIn = (rows) => Object.keys(rows).filter((key) => collectionOf(key) === collection && isAlive(rows[key]));
    const [now, then] = [aliveIn(current), aliveIn(backup)];
    const goes = (key) => !isAlive(after.get(key));
    return { collection, now: now.length, backup: then.length, deleted: now.filter(goes).length, orphans: then.filter(goes).length };
  });
}

const sorted = (value) => (value === null || typeof value !== 'object' ? value : Object.fromEntries(Object.keys(value).sort().map((key) => [key, sorted(value[key])])));

/** Of all rows and the epoch, without the server's times: tells later, also without the backup, that all of it arrived. */
export function digestOf(rows, epoch) {
  const hash = createHash('sha256').update(`${epoch}\n`);
  for (const key of Object.keys(rows).sort()) {
    const { updatedAt, deletedAt, ...rest } = rows[key];
    hash.update(`${key} ${deletedAt !== undefined} ${JSON.stringify(sorted(rest))}\n`);
  }
  return hash.digest('hex');
}

/**
 * `backup` and `current` are `{ rows, meta }` of one account. Throws a `Stop` if any part of it could not be written.
 * `maxRows` is for tests, which need many parts of few rows.
 */
export function planOf({ uid, backup, current, minWriteSchema = null, minEpoch, maxRows }) {
  checkRows(backup.rows, 'of the backup', rowProblem);
  checkRows(current.rows, 'on the server', envelopeProblem);
  if (!Object.values(backup.rows).some(isAlive)) throw new Stop('The account has no living rows in the backup.');
  const rows = orderedRows(backup.rows, current.rows);
  const old = rows.filter(([, row]) => row.s < (minWriteSchema ?? 0));
  if (old.length > 0) throw new Stop(`${old.length} rows have a schema below config/sync/minWriteSchema: this backup is from before a migration.`);
  const epoch = nextEpoch(current.meta, backup.meta, minEpoch);
  return {
    rows,
    parts: partsOf(rows, uid, maxRows),
    epoch,
    digest: digestOf(Object.fromEntries(rows), epoch),
    counts: countsOf(backup.rows, current.rows, rows),
  };
}
