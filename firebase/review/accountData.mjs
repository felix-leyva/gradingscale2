// What one account has on the server, how it is copied and how it is deleted. Past the rules, like the app's own deletion
// (sync architecture 13.3): marker, shares and sharer code, data, sign-in. Every step can run again after a stop.
import { ServerValue } from 'firebase-admin/database';
import { answered, HOLD, ROOT } from './database.mjs';
import { notePath, readRecord } from './restoreServer.mjs';
import { Stop } from './review.mjs';

export const UID = /^[^.#$[\]/\x00-\x1f\x7f]{1,128}$/;

/** As in a restore: a teacher's rows are megabytes. */
const TIME_LIMIT_MS = 120_000;
/** So many rows go in one write: the server refuses a single write which removes a very large tree. */
export const ROWS_PER_WRITE = 500;

const valueAt = async (db, path) => (await answered(db.ref(path).get(), TIME_LIMIT_MS)).val();
const write = (db, values) => answered(db.ref().update(values), TIME_LIMIT_MS);
const isKey = (text) => typeof text === 'string' && UID.test(text);

const userNotFound = (error) => {
  if (error.code !== 'auth/user-not-found') throw error;
  return null;
};

/** By the address a request came from, or by uid: a sign-in can be gone while its data is still there. */
export async function findAccount(auth, who) {
  if (who.includes('@')) {
    const user = await answered(auth.getUserByEmail(who)).catch(userNotFound);
    if (!user) throw new Stop('No account signs in with that address. If its sign-in was already deleted, give the uid.');
    return { uid: user.uid, user };
  }
  if (!UID.test(who)) throw new Stop('That is neither an email address nor a uid.');
  return { uid: who, user: await answered(auth.getUser(who)).catch(userNotFound) };
}

/** `owners` is read whole, because `byOwner` is only the client's own list and can miss an item. */
async function ownedShares(db, uid) {
  const owners = (await valueAt(db, `${ROOT}/owners`)) ?? {};
  return Object.keys(owners).filter((id) => owners[id] === uid || owners[id] === HOLD + uid).sort();
}

export async function readAccountData(db, uid) {
  const [sync, state, shares, sharerCode, acceptedRules, lastPublication, ban, restored] = await Promise.all([
    valueAt(db, `users/${uid}`),
    valueAt(db, `accountState/${uid}`),
    ownedShares(db, uid),
    valueAt(db, `${ROOT}/publishers/${uid}`),
    valueAt(db, `${ROOT}/terms/${uid}`),
    valueAt(db, `${ROOT}/rate/${uid}`),
    valueAt(db, `banned/${uid}`),
    valueAt(db, notePath(uid)),
  ]);
  return { sync, state, shares, sharerCode, acceptedRules, lastPublication, ban, restored };
}

export const isEmpty = ({ shares, ...rest }) => shares.length === 0 && Object.values(rest).every((value) => value === null);

/** Counts only: a row holds names and grades. */
export function summary({ sync, state, shares, sharerCode, acceptedRules }) {
  const counts = new Map();
  for (const row of Object.values(sync?.rows ?? {})) {
    if (row?.deletedAt === undefined) counts.set(String(row?.c), (counts.get(String(row?.c)) ?? 0) + 1);
  }
  const rows = [...counts].sort().map(([collection, count]) => `${/^[A-Za-z]{1,20}$/.test(collection) ? collection : '?'} ${count}`);
  return [
    `Synchronised: ${rows.length > 0 ? rows.join(', ') : 'nothing'}`,
    `Devices: ${Object.keys(sync?.meta?.devices ?? {}).length}`,
    `Accepted terms for students' data: ${sync?.meta?.terms === undefined ? 'no' : 'yes'}`,
    `Shared items: ${shares.length}`,
    `Sharer code: ${sharerCode === null ? 'no' : 'yes'}`,
    `Accepted sharing rules: ${acceptedRules === null ? 'no' : 'yes'}`,
    `Deletion already started: ${state?.deleting === undefined ? 'no' : 'yes'}`,
  ];
}

const profileOf = ({ email, displayName, photoURL }) => ({ email: email ?? null, displayName: displayName ?? null, photoURL: photoURL ?? null });

export async function copyOf(db, { uid, user }) {
  const data = await readAccountData(db, uid);
  const items = {};
  for (const id of data.shares) items[id] = await valueAt(db, `${ROOT}/items/${id}`);
  const signIn = user && {
    emailVerified: user.emailVerified,
    createdAt: user.metadata.creationTime,
    lastSignInAt: user.metadata.lastSignInTime,
    // The app removes the account's own name and picture (#279), not the ones the server keeps with a provider.
    ...profileOf(user),
    providers: user.providerData.map((provider) => ({ providerId: provider.providerId, uid: provider.uid, ...profileOf(provider) })),
  };
  const { sync, state, sharerCode, acceptedRules, lastPublication, ban, restored } = data;
  return { uid, signIn, accountState: state, sync, restored, sharing: { sharerCode, acceptedRules, lastPublication, ban, items } };
}

/** With everything about it, as a takedown does: the reports of an item that is gone have nothing left to say. */
const removalOf = (uid, id) => Object.fromEntries(
  [`items/${id}`, `index/gradeScales/${id}`, `index/rubrics/${id}`, `pending/${id}`, `owners/${id}`, `reports/${id}`, `personReports/${id}`, `byOwner/${uid}/${id}`]
    .map((path) => [`${ROOT}/${path}`, null]),
);

/** The code stays taken for good, so that nobody can publish as this teacher. */
async function retireSharer(db, uid) {
  const code = await valueAt(db, `${ROOT}/publishers/${uid}`);
  if (code === null) return;
  const own = isKey(code) && (await valueAt(db, `${ROOT}/publisherUids/${code}`)) === uid;
  await write(db, { [`${ROOT}/publishers/${uid}`]: null, ...(own ? { [`${ROOT}/publisherUids/${code}`]: 'retired' } : {}) });
}

/** After the marker nothing adds a row, so they can go in parts; a stopped run finds the rest. */
async function removeRows(db, uid) {
  const keys = Object.keys((await valueAt(db, `users/${uid}/rows`)) ?? {});
  for (let from = 0; from < keys.length; from += ROWS_PER_WRITE) {
    await write(db, Object.fromEntries(keys.slice(from, from + ROWS_PER_WRITE).map((key) => [`users/${uid}/rows/${key}`, null])));
  }
}

/** A restore which writes rows of this account would bring names back. */
export async function refuseRestore(db, uid) {
  const record = await readRecord(db);
  if (record?.uid === uid) throw new Stop('A restore of this account is not finished. End it with "node restore.mjs resume" first.');
}

export async function deleteAccount({ db, auth, say }, { uid, user }, removeShares) {
  // First, and never taken back: from here the rules refuse every new write and share of the account.
  if ((await valueAt(db, `accountState/${uid}/deleting`)) === null) await write(db, { [`accountState/${uid}/deleting`]: ServerValue.TIMESTAMP });
  say('Marked as being deleted.');
  if (removeShares) {
    // Read again: something may have been shared before the marker.
    const shares = await ownedShares(db, uid);
    for (const id of shares) await write(db, removalOf(uid, id));
    await write(db, { [`${ROOT}/byOwner/${uid}`]: null });
    say(`Removed ${shares.length} shared items.`);
  }
  await retireSharer(db, uid);
  await removeRows(db, uid);
  await write(db, { [`users/${uid}`]: null, [`${ROOT}/terms/${uid}`]: null, [notePath(uid)]: null });
  say('Deleted the synchronised data.');
  if (user) await answered(auth.deleteUser(uid)).catch(userNotFound);
  say(user ? 'Deleted the sign-in.' : 'There was no sign-in to delete.');
}
