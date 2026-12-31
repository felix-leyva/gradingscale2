import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { onAlert } from '../onAlert.mjs';
import { alertMessage, eventOf, fakeClient, FIRST, PUBLISHED, PUBLISHED_MS, SECOND } from './support.mjs';

const LIST = `${FIRST}, ${SECOND}`;

/** One event; `error` is what Pub/Sub would answer with a retry. */
async function receive(event, { client = fakeClient(), ...options } = {}) {
  // Not a default value, so that a test can leave the variable unset.
  const { instances } = { instances: LIST, ...options };
  const logged = [];
  const outcome = await onAlert(event, { instances, client, now: () => PUBLISHED_MS + 1000, log: (entry) => logged.push(entry) })
    .then(() => ({}), (error) => ({ error }));
  return { ...outcome, logged, calls: client.calls };
}

describe('traffic alert', () => {
  test('looks at the configured database, then disables it', async () => {
    const { error, calls, logged } = await receive(eventOf(alertMessage()));

    assert.equal(error, undefined);
    assert.deepEqual(calls, [['get', SECOND], ['disable', SECOND]]);
    assert.deepEqual(logged, [{
      decision: 'disabled',
      disabledAt: '2030-01-01T10:00:01.000Z',
      database: 'demo-x-test',
      incidentId: 'demo-incident',
      startedAt: PUBLISHED_MS / 1000 - 3600,
      publishedAt: PUBLISHED,
    }]);
  });

  test('disables nothing but an active user database', async () => {
    for (const [instance, reason] of [
      [{ type: 'DEFAULT_DATABASE', state: 'ACTIVE' }, /not a user database/],
      [{ state: 'ACTIVE' }, /not a user database/],
      [{ type: 'USER_DATABASE', state: 'DISABLED' }, /DISABLED/],
      [{ type: 'USER_DATABASE', state: 'DELETED' }, /DELETED/],
      [{ type: 'USER_DATABASE' }, /undefined/],
    ]) {
      const { error, calls, logged } = await receive(eventOf(alertMessage()), { client: fakeClient({ instance }) });
      assert.equal(error, undefined);
      assert.deepEqual(calls, [['get', SECOND]]);
      assert.match(logged[0].reason, reason);
    }
  });

  test('a refused call is logged and ends in a retry', async () => {
    for (const [fail, asked] of [['get', ['get']], ['disable', ['get', 'disable']]]) {
      const { error, calls, logged } = await receive(eventOf(alertMessage()), { client: fakeClient({ fail }) });
      assert.equal(error.message, `refused: ${fail}`);
      assert.deepEqual(calls.map(([method]) => method), asked);
      assert.deepEqual(logged.map(({ decision }) => decision), ['failed']);
    }
  });

  test('a message without an order makes no call and is not sent again', async () => {
    for (const event of [
      eventOf(alertMessage(({ incident }) => { incident.state = 'closed'; })),
      eventOf(alertMessage(), '2030-01-01T09:00:00Z'),
      eventOf(alertMessage(), 'soon'),
      eventOf('{"version": "1.2"'),
      eventOf('null'),
      eventOf('{}'),
      { time: PUBLISHED, data: { message: {} } },
      { time: PUBLISHED, data: null },
      {},
      undefined,
    ]) {
      const { error, calls, logged } = await receive(event);
      assert.equal(error, undefined);
      assert.deepEqual(calls, []);
      assert.deepEqual(logged.map(({ decision }) => decision), ['ignored']);
    }
  });

  test('a wrong STOP_INSTANCES is an error for every message', async () => {
    for (const instances of [undefined, '', ' ', ',', `${SECOND},`, 'demo-x-test', `${SECOND};${FIRST}`, SECOND.replace('europe-west1', '-'), `${SECOND}/x`]) {
      for (const message of [alertMessage(), {}]) {
        const { error, calls } = await receive(eventOf(message), { instances });
        assert.match(error?.message ?? '', /STOP_INSTANCES/, instances);
        assert.deepEqual(calls, []);
      }
    }
    assert.equal((await receive(eventOf(alertMessage()), { instances: SECOND })).calls.length, 2);
  });

  test('the log holds no link', async () => {
    for (const options of [{}, { client: fakeClient({ fail: 'disable' }) }]) {
      const { logged } = await receive(eventOf(alertMessage()), options);
      assert.doesNotMatch(JSON.stringify(logged), /http|monitoring\.invalid/);
    }
  });
});
