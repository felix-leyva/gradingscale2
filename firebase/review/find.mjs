// Finds the id of a share from what an email notice says about it: the app shows no id.
import { read } from './database.mjs';
import { date, printable, shownId } from './show.mjs';

const BATCH = 25;
const SEARCHED = ['name', 'sharedBy', 'city', 'subject'];

/** What a person reads as the same text is the same: case, accents, invisible characters and spacing do not count. */
const comparable = (text) => text.normalize('NFKD').replace(/[\p{M}\p{Cf}]/gu, '').toUpperCase().replace(/\s+/g, ' ').trim();

/** An empty text would match every share. */
export const isSearchable = (text) => comparable(text) !== '';

/** `owners` has every share the app made, listed or not; the others also those made by the admin. */
async function shareIds(db) {
  const ids = new Set();
  for (const node of ['owners', 'index/gradeScales', 'index/rubrics', 'pending']) {
    for (const id of Object.keys((await read(db, node)) ?? {})) ids.add(id);
  }
  return [...ids];
}

function matchLine(id, type, meta, createdAt) {
  const details = [['city', meta.city], ['subject', meta.subject], ['Shared by', meta.sharedBy]]
    .filter(([, value]) => value !== undefined)
    .map(([label, value]) => `  ${label} ${printable(value)}`);
  return `${shownId(id)}  ${printable(type)} ${printable(meta.country)} ${printable(meta.name)}${details.join('')}  ${date(createdAt)}`;
}

export async function find({ db, say }, text) {
  const wanted = comparable(text);
  const matches = (meta) => SEARCHED.some((field) => typeof meta?.[field] === 'string' && comparable(meta[field]).includes(wanted));
  const ids = await shareIds(db);
  let found = 0;
  for (let start = 0; start < ids.length; start += BATCH) {
    const batch = ids.slice(start, start + BATCH);
    const metas = await Promise.all(batch.map((id) => read(db, `items/${id}/meta`)));
    for (const [at, id] of batch.entries()) {
      if (!matches(metas[at])) continue;
      say(matchLine(id, await read(db, `items/${id}/type`), metas[at], await read(db, `items/${id}/createdAt`)));
      found += 1;
    }
  }
  say(found === 0 ? 'Nothing found.' : `Found: ${found}.`);
}
