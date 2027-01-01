import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { stopOrder } from '../stopOrder.mjs';
import { alertMessage, FIRST, PUBLISHED, PUBLISHED_MS, SECOND } from './support.mjs';

const TEN_MINUTES = 10 * 60 * 1000;
const order = (message, { publishedAt = PUBLISHED, now = PUBLISHED_MS, instances = [FIRST, SECOND] } = {}) =>
  stopOrder(message, { publishedAt, now, instances });

describe('stop order', () => {
  test('an open incident names the configured database', () => {
    assert.deepEqual(order(alertMessage()), { name: SECOND });
    assert.deepEqual(order(alertMessage(({ incident }) => { incident.resource.labels.table_name = 'demo-other-test'; })), { name: FIRST });
  });

  test('a repeated notification counts like the first', () => {
    assert.deepEqual(order(alertMessage(({ incident }) => { incident.renotify = true; })), { name: SECOND });
  });

  test('each condition alone makes it ignore the message', () => {
    for (const [change, reason] of [
      [(message) => { message.version = '1.1'; }, /version/],
      [(message) => { message.version = 1.2; }, /version/],
      [({ incident }) => { incident.state = 'closed'; }, /not open/],
      [({ incident }) => { incident.policy_user_labels.stop_switch = 'watch'; }, /not a stop switch/],
      [({ incident }) => { incident.metric.type = 'firebasedatabase.googleapis.com/network/sent_payload_bytes_count'; }, /metric/],
      [({ incident }) => { incident.resource.type = 'global'; }, /resource type/],
      [({ incident }) => { incident.resource.labels.table_name = 'demo-unlisted-test'; }, /STOP_INSTANCES/],
      [({ incident }) => { incident.resource.labels.table_name = 'demo-x'; }, /STOP_INSTANCES/],
      [({ incident }) => { incident.resource.labels.table_name = 'x-test'; }, /STOP_INSTANCES/],
      [({ incident }) => { incident.resource.labels.table_name = 'demo-x-test-2'; }, /STOP_INSTANCES/],
      [({ incident }) => { incident.resource.labels.table_name = SECOND; }, /STOP_INSTANCES/],
    ]) {
      const { name, ignore } = order(alertMessage(change));
      assert.equal(name, undefined, String(change));
      assert.match(ignore, reason);
    }
  });

  test('a missing field is ignored and does not throw', () => {
    for (const change of [
      (message) => { delete message.version; },
      (message) => { delete message.incident; },
      ({ incident }) => { delete incident.state; },
      ({ incident }) => { delete incident.policy_user_labels; },
      ({ incident }) => { delete incident.metric; },
      ({ incident }) => { delete incident.resource; },
      ({ incident }) => { delete incident.resource.labels; },
      ({ incident }) => { delete incident.resource.labels.table_name; },
    ]) assert.ok(order(alertMessage(change)).ignore, String(change));
    for (const message of [undefined, null, 5, 'open', [], {}]) assert.ok(order(message).ignore, JSON.stringify(message));
  });

  test('a message counts for ten minutes after it was published', () => {
    assert.deepEqual(order(alertMessage(), { now: PUBLISHED_MS + TEN_MINUTES }), { name: SECOND });
    assert.match(order(alertMessage(), { now: PUBLISHED_MS + TEN_MINUTES + 1 }).ignore, /too old/);
    for (const publishedAt of ['', 'soon', null]) assert.match(order(alertMessage(), { publishedAt }).ignore, /readable time/, publishedAt);
    assert.match(stopOrder(alertMessage(), { now: PUBLISHED_MS, instances: [SECOND] }).ignore, /readable time/);
  });
});
