import assert from 'node:assert/strict';
import { test } from 'node:test';
import { seal } from './seal.mjs';

test('close waits for the change under way and refuses every later one', async () => {
  const done = [];
  let finish;
  const gate = seal();
  const database = gate.database({
    deploy: () => new Promise((resolve) => { finish = () => { done.push('deploy'); resolve(); }; }),
    set: async () => done.push('set'),
    rest: () => 'url',
  });
  const deploying = database.deploy();
  const closing = gate.close().then(() => done.push('closed'));
  await new Promise((resolve) => setImmediate(resolve));
  finish();
  await Promise.all([deploying, closing]);
  assert.deepEqual(done, ['deploy', 'closed']);
  await assert.rejects(() => database.set(), /closing/);
  await assert.rejects(() => database.deploy(), /closing/);
  assert.throws(() => database.rest(), /closing/);
});
