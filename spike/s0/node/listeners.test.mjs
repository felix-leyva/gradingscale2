import assert from 'node:assert/strict';
import { test } from 'node:test';
import { keepListening, reachInstance } from './listeners.mjs';

function fakeAgents(platforms) {
  const events = [];
  const listeners = [];
  const state = Object.fromEntries(platforms.map((name) => [name, { generation: 0, url: null }]));
  return {
    events,
    state,
    connect(urlFor, names = platforms) {
      for (const name of names) state[name] = { generation: state[name].generation + 1, url: urlFor(name) };
      return Object.fromEntries(names.map((name) => [name, state[name].generation]));
    },
    current: (platform) => state[platform].generation,
    onReport: (listener) => listeners.push(listener),
    async report(platform, what, generation = state[platform].generation, detail = '') {
      const event = { platform, what, generation, detail };
      events.push(event);
      await Promise.all(listeners.map((listener) => listener(event)));
    },
    waitForPolls: async () => [],
    async waitForEach(names, matches) {
      return names.filter((name) => !events.some((e) => e.platform === name && matches(e)));
    },
  };
}

test('the put of a stream reopened with the old token does not count as the reconnect', async () => {
  const agents = fakeAgents(['web']);
  agents.connect(() => 'old');
  const counts = keepListening({ agents, oldUrl: () => 'old', freshStream: async () => ({ urlFor: () => 'fresh', expiresAt: 300 }), expiresAt: 100, now: () => 0, pause: async () => {} });
  await agents.report('web', 'stream-over');
  assert.deepEqual(agents.state.web, { generation: 2, url: 'old' });
  await agents.report('web', 'put');
  assert.equal(agents.events.some(counts), false);
  await agents.report('web', 'auth_revoked');
  assert.deepEqual(agents.state.web, { generation: 3, url: 'fresh' });
  assert.equal(agents.events.some(counts), false);
  await agents.report('web', 'stream-over', 2);
  await agents.report('web', 'put');
  assert.equal(agents.events.filter(counts).length, 1);
});

test('a stream that ends after its revocation or after the expiry is not reopened with the old token', async () => {
  const agents = fakeAgents(['web']);
  agents.connect(() => 'old');
  let time = 0;
  keepListening({ agents, oldUrl: () => 'old', freshStream: async () => ({ urlFor: () => 'fresh', expiresAt: 300 }), expiresAt: 100, now: () => time, pause: async () => {} });
  await agents.report('web', 'auth_revoked');
  await agents.report('web', 'stream-over', 1);
  time = 200;
  await agents.report('web', 'stream-over');
  assert.deepEqual(agents.state.web, { generation: 3, url: 'fresh' });
});

test('a failed refresh is logged and does not throw', async () => {
  const agents = fakeAgents(['web']);
  agents.connect(() => 'old');
  const counts = keepListening({ agents, oldUrl: () => 'old', freshStream: async () => { throw new Error('offline'); }, expiresAt: 100 });
  await agents.report('web', 'auth_revoked');
  assert.equal(agents.events.some(counts), false);
});

test('a listener the instance does not answer stops the run', async () => {
  const agents = fakeAgents(['web', 'desktop']);
  const waiting = agents.waitForEach;
  agents.waitForEach = async (names, matches) => {
    await agents.report('web', 'error', 1, 'status=401 body=Permission denied');
    await agents.report('desktop', 'error', 1, 'SSLHandshakeException');
    return waiting(names, matches);
  };
  await assert.rejects(() => reachInstance(agents, ['web', 'desktop'], () => 'url'), /No answer.*desktop/);
});

/** `during` runs inside each wait, so a test can change the world while a reopen is pending. */
function dropping({ during = () => {} } = {}) {
  const agents = fakeAgents(['web']);
  agents.connect(() => 'old');
  const clock = { time: 0 };
  const waits = [];
  const pause = async (millis) => {
    waits.push(millis);
    during(agents, clock);
  };
  keepListening({ agents, oldUrl: () => 'old', freshStream: async () => ({ urlFor: () => 'fresh', expiresAt: 300 }), expiresAt: 100, now: () => clock.time, pause });
  return { agents, waits };
}

test('each early drop waits longer before the stream is reopened, five times at most', async () => {
  const { agents, waits } = dropping();
  for (let drop = 0; drop < 7; drop += 1) await agents.report('web', 'stream-over');
  assert.deepEqual(waits, [15_000, 30_000, 45_000, 60_000, 75_000]);
  assert.equal(agents.state.web.generation, 6);
});

test('a token that expires during the wait is not used again', async () => {
  const { agents, waits } = dropping({ during: (_, clock) => { clock.time = 200; } });
  await agents.report('web', 'stream-over');
  assert.equal(waits.length, 1);
  assert.equal(agents.state.web.generation, 1);
});

test('a stream opened during the wait is not replaced by the old one', async () => {
  const { agents } = dropping({ during: (fake) => fake.connect(() => 'new', ['web']) });
  await agents.report('web', 'stream-over');
  assert.deepEqual(agents.state.web, { generation: 2, url: 'new' });
});

test('a refreshed stream that drops before its put is reopened with its own token and attempts', async () => {
  const agents = fakeAgents(['web']);
  agents.connect(() => 'old');
  const clock = { time: 0 };
  const waits = [];
  const counts = keepListening({
    agents,
    oldUrl: () => 'old',
    expiresAt: 100,
    freshStream: async () => ({ urlFor: () => 'fresh', expiresAt: 300 }),
    now: () => clock.time,
    pause: async (millis) => waits.push(millis),
  });
  for (let drop = 0; drop < 5; drop += 1) await agents.report('web', 'stream-over');
  await agents.report('web', 'put');
  clock.time = 120;
  await agents.report('web', 'auth_revoked');
  assert.equal(agents.events.some(counts), false);
  waits.length = 0;
  for (let drop = 0; drop < 7; drop += 1) await agents.report('web', 'stream-over');
  assert.deepEqual(waits, [15_000, 30_000, 45_000, 60_000, 75_000]);
  assert.equal(agents.state.web.url, 'fresh');
  await agents.report('web', 'put');
  assert.equal(agents.events.filter(counts).length, 1);
});

test('a refreshed stream is not reopened after its own token expired', async () => {
  const agents = fakeAgents(['web']);
  agents.connect(() => 'old');
  const clock = { time: 120 };
  keepListening({
    agents,
    oldUrl: () => 'old',
    expiresAt: 100,
    freshStream: async () => ({ urlFor: () => 'fresh', expiresAt: 300 }),
    now: () => clock.time,
    pause: async () => {},
  });
  await agents.report('web', 'auth_revoked');
  clock.time = 300;
  await agents.report('web', 'stream-over');
  assert.equal(agents.state.web.generation, 2);
});
