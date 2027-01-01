// Reports about people, the shares of a sharer code, and the ban. As database.mjs, it works as the admin.
import { answered, HOLD, isKey, read, readUnlisted, ROOT } from './database.mjs';
import { earlierShare, printable, SHARE_ID, shownId } from './show.mjs';

/** What the app leaves in publisherUids/{code} when it deletes the account. */
export const RETIRED = 'retired';

const children = async (db, node) => (await read(db, node)) ?? {};

/** What became of the item a report was sent from; null while the id still holds it. */
function fate(report, createdAt, by) {
  const gone = createdAt === null;
  return gone || createdAt > report?.at || by !== report?.by ? earlierShare(gone) : null;
}

const personFirstThenNewest = (a, b) => Number(b.reason === 'person') - Number(a.reason === 'person') || (b.at ?? 0) - (a.at ?? 0);

/**
 * Reports about people by sharer code; those which name a person come first, then the newest. They outlive their
 * item (stop sharing leaves them), so all of them count, also when the item is gone or replaced.
 */
export async function readPeople(db) {
  const reports = [];
  for (const [id, byReporter] of Object.entries(await children(db, 'personReports'))) {
    const createdAt = await read(db, `items/${id}/createdAt`);
    const by = await read(db, `items/${id}/meta/by`);
    for (const [reporter, report] of Object.entries(byReporter)) {
      reports.push({ id, reporter, code: String(report?.by), reason: report?.reason, at: report?.at, fate: fate(report, createdAt, by) });
    }
  }
  const people = new Map();
  for (const report of reports.sort(personFirstThenNewest)) {
    if (!people.has(report.code)) people.set(report.code, { code: report.code, reports: [] });
    people.get(report.code).reports.push(report);
  }
  return [...people.values()];
}

/**
 * The ids whose item carries `code` now, out of the search index, `pending`, the unlisted ones and every id with a
 * report about a person (a hand-made listed item can be in none of the first three). `items` is never read whole.
 */
export async function sharesOf(db, code) {
  const [pending, index, owners, reported] = await Promise.all(
    ['pending', 'index', 'owners', 'personReports'].map((node) => children(db, node)),
  );
  const entries = [pending, ...Object.values(index)].flatMap((node) => Object.entries(node));
  const ids = new Set([
    ...entries.filter(([, entry]) => entry?.by === code).map(([id]) => id),
    ...(await readUnlisted(db, pending, index, owners)),
    ...Object.keys(reported),
  ]);
  const carrying = [];
  for (const id of ids) {
    if ((await read(db, `items/${id}/meta/by`)) === code) carrying.push(id);
  }
  return carrying.sort();
}

/** The owner without the mark of a hold. */
export const unheld = (owner) => (typeof owner === 'string' && owner.startsWith(HOLD) ? owner.slice(HOLD.length) : owner);

/**
 * Who a ban for `code` can reach: the uid behind the code and the current owners of `ids`, which differ after a
 * hand-over. `uids` maps each to the places which name it, `notes` says which places name nobody. Why every value
 * is checked: an owner can write any text into owners/{id}.
 */
export async function suspects(db, code, ids) {
  const uids = new Map();
  const notes = [];
  const add = (place, value, role) => {
    if (value === RETIRED) notes.push(`${place} says "retired": nobody to ban there.`);
    else if (value === null) notes.push(`${place} is empty: nobody to ban there.`);
    else if (typeof value !== 'string' || !isKey(value)) notes.push(`${place} holds ${printable(value)}, which is no database key: skipped.`);
    else uids.set(value, [...(uids.get(value) ?? []), `${place} (${role})`]);
  };
  if (SHARE_ID.test(code)) add(`publisherUids/${code}`, await read(db, `publisherUids/${code}`), 'behind the code');
  else notes.push('No sharer code: there is nobody behind one.');
  for (const id of ids) add(`owners/${shownId(id)}`, unheld(await read(db, `owners/${id}`)), 'current owner');
  return { uids, notes };
}

/** `/banned` is outside /shared/v1. Any value there stops publishing, and nothing else. */
export const ban = (db, uid) => answered(db.ref(`banned/${uid}`).set(true));

/**
 * Removes the reports `shown` (each with its `id` and `reporter`) from `node` and returns how many are gone. A
 * reporter may write over a report once the id holds a newer item, and that one stays.
 */
export async function dismiss(db, node, shown) {
  let removed = 0;
  for (const { id, reporter, at } of shown) {
    const removeShown = (current) => (current === null || current.at === at ? null : undefined);
    const { committed } = await answered(db.ref(`${ROOT}/${node}/${id}/${reporter}`).transaction(removeShown, undefined, false));
    if (committed) removed += 1;
  }
  return removed;
}
