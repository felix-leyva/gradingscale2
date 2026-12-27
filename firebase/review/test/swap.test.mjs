import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { handOver } from '../../test/support/sharing.mjs';
import { approve, takeDown } from '../database.mjs';
import { reviewGroup } from './support.mjs';

describe('swap between show and answer', () => {
  const context = reviewGroup('swap');

  for (const [name, decide] of [['approve', approve], ['reject', takeDown]]) {
    for (const second of ['Anna', 'Ben']) {
      test(`${name}: removed and published again under the same id by ${second}`, async () => {
        const id = await context.waiting('Anna', { name: 'Harmless' });
        const shown = await context.createdAt(id);
        assert.equal((await context.stopSharing('Anna', id)).status, 200);
        await context.waiting(second, { id, name: 'Something else' });
        const before = await context.everything();

        assert.equal(await decide(context.db, id, shown), 'changed');

        assert.deepEqual(await context.everything(), before);
        assert.equal(await context.peek(`owners/${id}`), context.client.uid(second));
        assert.ok(await context.peek(`pending/${id}`));
      });
    }

    test(`${name}: the owner stopped sharing meanwhile`, async () => {
      const id = await context.waiting('Anna');
      const shown = await context.createdAt(id);
      await context.stopSharing('Anna', id);
      const before = await context.everything();

      assert.equal(await decide(context.db, id, shown), 'changed');

      assert.deepEqual(await context.everything(), before);
      assert.equal(await context.peek(`owners/${id}`), null);
    });
  }

  /** `swap` runs when the run is about to take its hold, after everything it did before that. */
  const swappedBeforeHold = (db, id, swap) => ({
    ref(path) {
      const ref = db.ref(path);
      if (path !== `shared/v1/owners/${id}`) return ref;
      return { set: (value) => ref.set(value), transaction: async (...args) => (await swap(), ref.transaction(...args)) };
    },
  });

  for (const [name, decide] of [['approve', approve], ['takedown', takeDown]]) {
    test(`${name}: published again between the answer and the hold`, async () => {
      const id = await context.waiting('Anna', { name: 'Harmless' });
      const shown = await context.createdAt(id);
      let swapped;
      const db = swappedBeforeHold(context.db, id, async () => {
        assert.equal((await context.stopSharing('Anna', id)).status, 200);
        await context.waiting('Ben', { id, name: 'Something else' });
        swapped = await context.everything();
      });

      assert.equal(await decide(db, id, shown), 'changed');

      assert.ok(swapped);
      assert.deepEqual(await context.everything(), swapped);
    });
  }

  test('a hand-over keeps the content: the approval applies and the new owner stays', async () => {
    const id = await context.waiting('Anna');
    const shown = await context.createdAt(id);
    assert.equal((await context.patch('Anna', await handOver(context.client, 'Anna', 'Ben', [id]))).status, 200);

    assert.equal(await approve(context.db, id, shown), 'done');

    assert.equal(await context.peek(`owners/${id}`), context.client.uid('Ben'));
  });
});
