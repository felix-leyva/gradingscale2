// Which database, how it is opened, and everything the review reads from or writes to it. The Admin SDK bypasses the
// rules, so the invariants of /shared/v1 are kept here.
import { realpathSync } from 'node:fs';
import { sep } from 'node:path';
import { fileURLToPath } from 'node:url';
import { cert, deleteApp, initializeApp } from 'firebase-admin/app';
import { getDatabase } from 'firebase-admin/database';
import { instanceNameOf, requireDatabaseOf } from './environment.mjs';
import { Stop } from './stop.mjs';

export const ROOT = 'shared/v1';
export const HOLD = '!review!';
const TIME_LIMIT_MS = 30_000;
const THIS_COMPUTER = /^(127\.0\.0\.1|localhost|\[::1\]):\d+$/;
let connections = 0;

/**
 * Why: a database of the other environment than `--env` says is refused before it is opened. With an emulator the
 * flag may be left out, and production is no emulator.
 */
export function targetFrom(env, variable = 'REVIEW_DATABASE_URL', environment = undefined) {
  const target = databaseFrom(env, variable);
  if (!target.emulator) requireDatabaseOf(environment, target.url, variable);
  else if (environment === 'production') throw new Error('FIREBASE_DATABASE_EMULATOR_HOST is set: "--env production" needs the real database');
  return target;
}

/**
 * Of either environment: only for a database that is not written. The access token of the key or login must only ever
 * go to a Firebase database, and the address comes only from the caller, so the public repository names no instance.
 * `name` is what the person types before the first write.
 */
export function databaseFrom(env, variable) {
  const url = URL.parse(env[variable] ?? '');
  if (!url) throw new Error(`${variable} is missing or not a URL`);
  const emulator = env.FIREBASE_DATABASE_EMULATOR_HOST || null;
  if (emulator) {
    if (!THIS_COMPUTER.test(emulator)) throw new Error('The emulator host is not on this computer');
    const name = url.searchParams.get('ns');
    if (!name) throw new Error(`FIREBASE_DATABASE_EMULATOR_HOST is set, but ${variable} has no ?ns= (unset it for a real database)`);
    return { url: `${url.origin}/?ns=${encodeURIComponent(name)}`, name, keyPath: null, emulator };
  }
  const name = instanceNameOf(url.href);
  if (name === null) {
    throw new Error(`${variable} has to be https://<name>.<region>.firebasedatabase.app or https://<name>.firebaseio.com, without a path`);
  }
  return { url: url.origin, name, keyPath: keyOutsideRepository(env), emulator: null };
}

/** Both emulators or none: else the data would be real and the sign-in not, or the other way round. */
export function requireSameEmulators(env, target) {
  const authEmulator = env.FIREBASE_AUTH_EMULATOR_HOST || null;
  if (Boolean(target.emulator) !== Boolean(authEmulator)) {
    throw new Stop('Set both FIREBASE_DATABASE_EMULATOR_HOST and FIREBASE_AUTH_EMULATOR_HOST, or neither.');
  }
  if (authEmulator && !THIS_COMPUTER.test(authEmulator)) throw new Stop('The sign-in emulator is not on this computer');
}

function keyOutsideRepository(env) {
  if (!env.GOOGLE_APPLICATION_CREDENTIALS) throw new Error('GOOGLE_APPLICATION_CREDENTIALS is missing');
  let path;
  try {
    path = realpathSync(env.GOOGLE_APPLICATION_CREDENTIALS);
  } catch {
    throw new Error('The file that GOOGLE_APPLICATION_CREDENTIALS names does not exist');
  }
  if (isInRepository(path)) throw new Error('The file that GOOGLE_APPLICATION_CREDENTIALS names is inside the repository: move it out');
  return path;
}

/** `path` as `realpathSync` returns it, so that a link does not hide the place. */
export const isInRepository = (path) => path.startsWith(realpathSync(fileURLToPath(new URL('../..', import.meta.url))) + sep);

/** Why: the SDK sends an unacknowledged write again after reconnecting, so a run that waits could write late. */
export function abandon(why, next = 'check what is there, then run again') {
  process.stderr.write(`\n${why}. Check the URL, the key or login file and the network. A write may or may not have happened: ${next}.\n`);
  process.exit(1);
}

export function answered(operation, limit = TIME_LIMIT_MS, giveUp = abandon) {
  const timer = setTimeout(() => giveUp('No answer from the database'), limit);
  return operation.finally(() => clearTimeout(timer));
}

/** `as` is the `auth` the rules see; without it the connection is the admin's, past the rules. */
export function connect(target, key, { as, projectId, credential = key ? cert(key) : undefined, giveUp = abandon } = {}) {
  const options = {
    databaseURL: target.url,
    ...(projectId === undefined ? {} : { projectId }),
    ...(credential ? { credential } : {}),
    ...(as === undefined ? {} : { databaseAuthVariableOverride: as }),
  };
  // A name of its own, so that two connections can be open at once.
  const app = initializeApp(options, `connection-${(connections += 1)}`);
  const db = getDatabase(app);
  const connected = db.ref('.info/connected');
  let seen = false;
  connected.on('value', (snapshot) => {
    if (snapshot.val()) seen = true;
    else if (seen) giveUp('Connection lost');
  });
  return { app, db, close: () => (connected.off(), deleteApp(app)) };
}

/** Why: copy and compare get this for the source and never its database handle, so they have nothing to write with. */
export const readerOf = (db) => async (node) => (await answered(db.ref(node).get())).val();

export const read = async (db, path) => (await answered(db.ref(`${ROOT}/${path}`).get())).val();

export const createdAtOf = (item) => item?.createdAt ?? null;

const held = (owners) => Object.keys(owners).filter((id) => String(owners[id]).startsWith(HOLD));

export const heldIds = async (db) => held((await read(db, 'owners')) ?? {});

/** An older report is about an earlier item under the same id. */
export const reportsSince = (reports, createdAt) => (createdAt === null ? [] : reports.filter((report) => report?.at >= createdAt));

export const namesSomeone = ({ reports }) => reports.some((report) => report.reason === 'person');

/** Ids with an owner and a `listed: false` item which are neither waiting nor in search. */
export async function readUnlisted(db, pending, index, owners) {
  const indexed = new Set(Object.values(index).flatMap(Object.keys));
  const unlisted = [];
  for (const id of Object.keys(owners).filter((key) => !Object.hasOwn(pending, key) && !indexed.has(key))) {
    if ((await read(db, `items/${id}/listed`)) === false) unlisted.push(id);
  }
  return unlisted;
}

const newestFirst = (a, b) => (b.at ?? 0) - (a.at ?? 0);

/**
 * The reports about `id` out of `byUser`, newest first: `current` ones are about the item which is there, `earlier`
 * ones about a share which is `gone` or was replaced. Stop sharing and the deletion of an account leave them, so only
 * the review shows and removes them.
 */
export async function reportsAbout(db, id, byUser) {
  const createdAt = await read(db, `items/${id}/createdAt`);
  const all = Object.entries(byUser ?? {}).map(([reporter, report]) => ({ ...report, id, reporter })).sort(newestFirst);
  const current = reportsSince(all, createdAt);
  return { current, earlier: all.filter((report) => !current.includes(report)), gone: createdAt === null };
}

/** What needs a look. `items` is never read whole: anyone can fill it with large payloads. */
export async function readQueue(db) {
  const [pending, index, owners, reports] = await Promise.all(
    ['pending', 'index', 'owners', 'reports'].map(async (node) => (await read(db, node)) ?? {}),
  );
  const unlisted = await readUnlisted(db, pending, index, owners);
  const reported = [];
  const earlier = [];
  for (const [id, byUser] of Object.entries(reports)) {
    const about = await reportsAbout(db, id, byUser);
    if (about.current.length > 0) reported.push({ id, reports: about.current });
    if (about.earlier.length > 0) earlier.push({ id, reports: about.earlier, gone: about.gone });
  }
  // The app promises that reports which name a person are looked at first.
  const namedFirst = (a, b) => Number(namesSomeone(b)) - Number(namesSomeone(a));
  reported.sort(namedFirst);
  earlier.sort(namedFirst);
  const oldestFirst = Object.entries(pending)
    .map(([id, entry]) => ({ id, createdAt: entry?.createdAt ?? 0 }))
    .sort((a, b) => a.createdAt - b.createdAt || (a.id < b.id ? -1 : 1))
    .map(({ id }) => id);
  return { pending: oldestFirst, unlisted, reported, earlier, held: held(owners) };
}

const ownerOf = (db, id) => db.ref(`${ROOT}/owners/${id}`);

/** Moves owners/{id} to a value no client uid can equal; returns what was there, or null without an owner. */
export async function hold(db, id) {
  // The first call may see an uncached null: returning it lets the server answer with the real value.
  const freeze = (current) => (current === null ? null : HOLD + current);
  const { snapshot } = await answered(ownerOf(db, id).transaction(freeze, undefined, false));
  return snapshot.val() === null ? null : snapshot.val().slice(HOLD.length);
}

/** Ends a hold that an interrupted run left behind. */
export async function release(db, id) {
  const thaw = (current) => {
    if (current === null) return null;
    return current.startsWith(HOLD) ? current.slice(HOLD.length) : undefined;
  };
  await answered(ownerOf(db, id).transaction(thaw, undefined, false));
}

/**
 * Why: an id is free again after a full removal, so an owner can swap the content between "show" and the answer,
 * and RTDB has no conditional multi-path update. Under the hold the rules refuse every client change of the item
 * and its entries, so the check and the write see the same version.
 *
 * `write(item, pending, owner)` returns or resolves to the update below /shared/v1, which has to set or remove
 * owners/{id}, or null to refuse. Returns 'done', or 'changed' when nothing was written.
 */
export async function underHold(db, id, shownCreatedAt, write) {
  const owner = await hold(db, id);
  let written = false;
  try {
    const [item, pending] = await Promise.all([read(db, `items/${id}`), read(db, `pending/${id}`)]);
    const update = createdAtOf(item) === shownCreatedAt ? await write(item, pending, owner) : null;
    if (update === null) return 'changed';
    await answered(db.ref(ROOT).update(update));
    written = true;
    return 'done';
  } finally {
    if (!written && owner !== null) await answered(ownerOf(db, id).set(owner));
  }
}

/** The search entry from the item (never from `pending`). No text keys: the app computes them itself. */
export function indexEntry({ type, meta, createdAt }) {
  if (type !== 'gradeScales' && type !== 'rubrics') throw new Error(`Unknown type: ${type}`);
  const { country, name, by, city, subject, levelCount } = meta;
  const count = type === 'rubrics' ? meta.criteriaCount : meta.gradeCount;
  const fields = Object.entries({ country, name, by, city, subject, count, levelCount, createdAt });
  return { type, entry: Object.fromEntries(fields.filter(([, value]) => value !== undefined)) };
}

export function approve(db, id, shownCreatedAt) {
  return underHold(db, id, shownCreatedAt, (item, pending, owner) => {
    if (item?.listed !== false || !pending) return null;
    const { type, entry } = indexEntry(item);
    return { [`index/${type}/${id}`]: entry, [`items/${id}/listed`]: true, [`pending/${id}`]: null, [`owners/${id}`]: owner };
  });
}

/** Why: the current owner can write any text into owners/{id}, and such a text in a path would refuse the update. */
export const isKey = (text) => Boolean(text) && text.isWellFormed() && Buffer.byteLength(text) <= 768 && !/[.#$[\]/\x00-\x1f\x7f]/.test(text);

/**
 * The reports about people which go with the item under `id`. One which names another code is about an earlier share
 * under the id, by somebody else, and stays. Without an item or its code, everything under the id goes.
 */
async function personReportsGoing(db, id, code) {
  if (code === undefined) return { [`personReports/${id}`]: null };
  const reports = Object.entries((await read(db, `personReports/${id}`)) ?? {});
  const naming = reports.filter(([, report]) => report?.by === code);
  return Object.fromEntries(naming.map(([reporter]) => [`personReports/${id}/${reporter}`, null]));
}

export function takeDown(db, id, shownCreatedAt) {
  return underHold(db, id, shownCreatedAt, async (item, _pending, owner) => ({
    [`items/${id}`]: null,
    [`index/gradeScales/${id}`]: null,
    [`index/rubrics/${id}`]: null,
    [`pending/${id}`]: null,
    [`owners/${id}`]: null,
    [`reports/${id}`]: null,
    ...(await personReportsGoing(db, id, item?.meta?.by)),
    ...(isKey(owner) ? { [`byOwner/${owner}/${id}`]: null } : {}),
  }));
}
