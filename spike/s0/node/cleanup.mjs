// Leaves the test instance closed and empty and the test users deleted. Every step is tried, whatever
// happened to the ones before; the same code serves the end of a run, a signal and `--cleanup`.
import { rm, readFile } from 'node:fs/promises';
import { forgetUser } from './auth.mjs';
import { describeError, log } from './redact.mjs';

export const DENY_ALL = { rules: { '.read': false, '.write': false } };

/** The paths the script writes; nothing else is ever removed. */
export const WRITTEN = ['/config', '/accountState', '/users', '/shared'];

export async function readMarker(path) {
  try {
    return JSON.parse(await readFile(path, 'utf8'));
  } catch (error) {
    if (error.code !== 'ENOENT') throw error;
    return null;
  }
}

export async function cleanup({ database, auth, store, markerPath }) {
  const failures = [];
  const attempt = async (step, work) => {
    try {
      await work();
      log('cleanup', { step, done: true });
    } catch (error) {
      failures.push(step);
      log('cleanup', { step, done: false, error: describeError(error) });
    }
  };

  const marker = await readMarker(markerPath);
  if (marker && marker.instance === database.instance && marker.emptyAtStart === true) {
    await attempt('deploy deny-all', () => database.deploy(DENY_ALL));
    for (const path of WRITTEN) await attempt(`remove ${path}`, () => database.set(path, null));
  } else {
    log('cleanup', { step: 'data', done: false, error: 'no marker of an empty start for this instance: nothing is removed' });
  }

  for (const [role, user] of Object.entries((await store.read()).users)) {
    await attempt(`delete user ${role}`, async () => {
      try {
        const fresh = await auth.refresh(user.refreshToken);
        await auth.remove(fresh.idToken);
      } catch (error) {
        // Deleted by the run itself (user B), or by an earlier cleanup.
        if (!/USER_NOT_FOUND|TOKEN_EXPIRED|USER_DISABLED/.test(error.message)) throw error;
      }
      await forgetUser(store, role);
    });
  }

  await attempt('signed out is refused', async () => {
    const response = await fetch(database.rest('/users'));
    if (response.status !== 401) throw new Error(`got ${response.status}`);
  });
  await attempt('instance is empty', async () => {
    const rest = await database.get('/');
    if (rest !== null) throw new Error(`still holds: ${Object.keys(rest).join(', ')}`);
    await rm(markerPath, { force: true });
  });
  log('cleanup-over', { failed: failures, users: (await store.read()).created });
  return failures;
}
