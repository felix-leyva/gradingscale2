import assert from 'node:assert/strict';
import { access, mkdtemp, rm, writeFile } from 'node:fs/promises';
import { createServer } from 'node:http';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { test } from 'node:test';
import { userStore } from './auth.mjs';
import { DENY_ALL, cleanup } from './cleanup.mjs';

/** A database and Auth in memory; `deploys` says which deploys fail, `open` whether deny-all takes effect. */
async function setup(t, { deploys = () => true, takesEffect = true, marker = true } = {}) {
  const directory = await mkdtemp(join(tmpdir(), 's0-cleanup-'));
  const server = createServer((request, response) => response.writeHead(state.open ? 200 : 401).end('null'));
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  t.after(async () => {
    server.close();
    await rm(directory, { recursive: true, force: true });
  });
  const state = { open: true, deployed: [], removed: [], deletedUsers: [], attempts: 0 };
  const store = userStore(join(directory, 'users.json'));
  await store.write({ created: 3, users: { A: { refreshToken: 'a' }, B: { refreshToken: 'b' } } });
  const markerPath = join(directory, 'marker.json');
  if (marker) await writeFile(markerPath, JSON.stringify({ instance: 'x-s0-test', emptyAtStart: true }));
  const database = {
    instance: 'x-s0-test',
    deploy: async (rules) => {
      state.attempts += 1;
      if (!deploys(state.attempts)) throw new Error('deploy failed');
      state.deployed.push(rules);
      if (takesEffect) state.open = false;
    },
    set: async (path) => state.removed.push(path),
    get: async () => null,
    rest: () => `http://127.0.0.1:${server.address().port}/`,
  };
  const auth = {
    refresh: async (token) => {
      if (state.deletedUsers.includes(token)) throw new Error('Auth 400: USER_NOT_FOUND');
      return { idToken: token };
    },
    remove: async (token) => state.deletedUsers.push(token),
  };
  const run = () => cleanup({ database, auth, store, markerPath, delays: [1] });
  const markerStays = () => access(markerPath).then(() => true, () => false);
  return { state, store, run, markerStays };
}

test('a clean cleanup deploys deny-all, deletes the users and removes the marker', async (t) => {
  const { state, run, markerStays } = await setup(t);
  assert.deepEqual(await run(), []);
  assert.deepEqual(state.deployed, [DENY_ALL]);
  assert.deepEqual(state.deletedUsers, ['a', 'b']);
  assert.equal(await markerStays(), false);
});

test('a deploy that fails once is repeated', async (t) => {
  const { state, run } = await setup(t, { deploys: (attempt) => attempt > 1 });
  assert.deepEqual(await run(), []);
  assert.equal(state.attempts, 2);
});

test('while the deploy fails the marker and the users stay, and the next cleanup closes', async (t) => {
  let working = false;
  const { state, store, run, markerStays } = await setup(t, { deploys: () => working });
  assert.ok((await run()).includes('deploy deny-all'));
  assert.equal(state.removed.length, 4);
  assert.deepEqual(state.deletedUsers, []);
  assert.equal(await markerStays(), true);
  working = true;
  assert.deepEqual(await run(), []);
  assert.deepEqual(state.deployed, [DENY_ALL]);
  assert.deepEqual(Object.keys((await store.read()).users), []);
  assert.equal(await markerStays(), false);
});

test('a deploy that reports success but leaves signed-in reads open is a failure', async (t) => {
  const { state, run, markerStays } = await setup(t, { takesEffect: false });
  assert.deepEqual(await run(), ['deploy deny-all']);
  assert.deepEqual(state.deletedUsers, []);
  assert.equal(await markerStays(), true);
});

test('deny-all is deployed without a marker too, and nothing is removed', async (t) => {
  const { state, run } = await setup(t, { marker: false });
  assert.deepEqual(await run(), []);
  assert.deepEqual(state.deployed, [DENY_ALL]);
  assert.deepEqual(state.removed, []);
});
