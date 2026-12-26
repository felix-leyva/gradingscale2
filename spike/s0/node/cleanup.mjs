// Leaves the test instance closed and empty and the test users deleted. Every step is tried, whatever
// happened to the ones before; the same code serves the end of a run, a signal and `--cleanup`.
import { rm, readFile } from 'node:fs/promises';
import { forgetUser } from './auth.mjs';
import { describeError, log } from './redact.mjs';
import { retry } from './retry.mjs';

export const DENY_ALL = { rules: { '.read': false, '.write': false } };

/** The paths the script writes; nothing else is ever removed. */
export const WRITTEN = ['/config', '/accountState', '/users', '/shared'];

/** Refresh answers for a user who is not there any more. */
const GONE = /USER_NOT_FOUND|TOKEN_EXPIRED|USER_DISABLED/;

export async function readMarker(path) {
  try {
    return JSON.parse(await readFile(path, 'utf8'));
  } catch (error) {
    if (error.code !== 'ENOENT') throw error;
    return null;
  }
}

/**
 * Asks as a signed-in test user: `/config/sync` is readable for one under every rule set the run deploys,
 * so only a 401 shows deny-all. Returns false when no test user is left to ask with.
 */
async function proveClosed(database, auth, store) {
  for (const user of Object.values((await store.read()).users)) {
    let idToken;
    try {
      ({ idToken } = await auth.refresh(user.refreshToken));
    } catch (error) {
      if (GONE.test(error.message)) continue;
      throw error;
    }
    const response = await fetch(database.rest('/config/sync', { auth: idToken }), { signal: AbortSignal.timeout(30_000) });
    if (response.status !== 401) throw new Error(`Not closed: a signed-in read still gets ${response.status}`);
    return true;
  }
  return false;
}

export async function cleanup({ database, auth, store, markerPath, delays }) {
  const failures = [];
  const attempt = async (step, work) => {
    try {
      await work();
      log('cleanup', { step, done: true });
      return true;
    } catch (error) {
      failures.push(step);
      log('cleanup', { step, done: false, error: describeError(error) });
      return false;
    }
  };

  // The rules first, on every cleanup and whatever the marker says: nothing else may leave them open.
  let proven = false;
  const closed = await attempt('deploy deny-all', () => retry(async () => {
    await database.deploy(DENY_ALL);
    proven = await proveClosed(database, auth, store);
  }, { delays }));
  if (closed) log('cleanup', { step: 'deny-all proven by a refused signed-in read', done: proven });

  let marker = null;
  await attempt('read the marker', async () => {
    marker = await readMarker(markerPath);
  });
  if (marker && marker.instance === database.instance && marker.emptyAtStart === true) {
    for (const path of WRITTEN) await attempt(`remove ${path}`, () => database.set(path, null));
  } else {
    log('cleanup', { step: 'data', done: false, error: 'no marker of an empty start for this instance: nothing is removed' });
  }

  // While the rules may be open the users stay: their tokens are what proves the deny-all next time.
  if (closed) {
    for (const [role, user] of Object.entries((await store.read()).users)) {
      await attempt(`delete user ${role}`, async () => {
        try {
          const fresh = await auth.refresh(user.refreshToken);
          await auth.remove(fresh.idToken);
        } catch (error) {
          // Deleted by the run itself (user B), or by an earlier cleanup.
          if (!GONE.test(error.message)) throw error;
        }
        await forgetUser(store, role);
      });
    }
  } else {
    log('cleanup', { step: 'users', done: false, error: 'kept until deny-all holds: run --cleanup again' });
  }

  await attempt('instance is empty', async () => {
    const rest = await database.get('/');
    if (rest !== null) throw new Error(`still holds: ${Object.keys(rest).join(', ')}`);
  });
  // The marker goes last and only after a clean run: it is what lets --cleanup remove data again.
  if (failures.length === 0) await attempt('remove the marker', () => rm(markerPath, { force: true }));
  log('cleanup-over', { failed: failures, users: (await store.read()).created });
  return failures;
}
