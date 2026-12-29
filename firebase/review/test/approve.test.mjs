import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { FULL_META } from '../../test/support/sharing.mjs';
import { approve } from '../database.mjs';
import { reviewGroup, run, SHARED } from './support.mjs';

describe('approve', () => {
  const context = reviewGroup('approve');

  const inCountry = async (type, country) => {
    const { client } = context;
    const query = { orderBy: '"country"', equalTo: JSON.stringify(country) };
    return (await client.send('GET', `${SHARED}/index/${type}`, { token: client.token('Reader'), query })).body;
  };

  for (const type of ['rubrics', 'gradeScales']) {
    test(`a waiting ${type} share is found by country, with the entry the app would have written`, async () => {
      const other = await context.waiting('Other', { type, name: 'Other' });
      const id = await context.waiting('Anna', { type, meta: FULL_META, city: 'Berlin' });
      const { type: _type, ...entry } = await context.peek(`pending/${id}`);

      assert.equal(await approve(context.db, id, await context.createdAt(id)), 'done');

      assert.deepEqual(await inCountry(type, 'DE'), { [id]: entry });
      assert.equal(entry.count, type === 'rubrics' ? FULL_META.criteriaCount : FULL_META.gradeCount);
      assert.equal(await context.peek(`items/${id}/listed`), true);
      assert.equal(await context.peek(`pending/${id}`), null);
      assert.equal(await context.peek(`owners/${id}`), context.client.uid('Anna'));
      assert.ok(await context.peek(`pending/${other}`));
      assert.equal(await context.peek(`items/${other}/listed`), false);
      assert.equal((await context.stopSharing('Anna', id)).status, 200);
    });
  }

  test('a share without city, subject and counts gets an entry without them', async () => {
    const id = await context.waiting('Anna');

    await approve(context.db, id, await context.createdAt(id));

    assert.deepEqual(Object.keys(await context.peek(`index/rubrics/${id}`)).sort(), ['by', 'country', 'createdAt', 'name']);
  });

  test('the entry comes from the item, not from a pending entry that says something else', async () => {
    const id = await context.waiting('Anna', { name: 'Essay' });
    await context.seed(`pending/${id}/name`, 'Something else');

    await approve(context.db, id, await context.createdAt(id));

    assert.equal(await context.peek(`index/rubrics/${id}/name`), 'Essay');
  });

  test('a share that is listed already is not offered for approval and not touched', async () => {
    const id = await context.listed('Anna');
    await context.seed(`pending/${id}`, { type: 'rubrics', country: 'DE', name: 'Essay', createdAt: 1 });
    const { asked } = await run(context, 'review', ['s']);
    assert.doesNotMatch(asked[0], /\[a\]pprove/);
    const before = await context.everything();

    assert.equal(await approve(context.db, id, await context.createdAt(id)), 'changed');

    assert.deepEqual(await context.everything(), before);
  });

  test('a share whose pending entry its owner deleted after it was shown is not put into search', async () => {
    const id = await context.waiting('Anna');
    const shown = await context.createdAt(id);
    assert.equal((await context.patch('Anna', { [`pending/${id}`]: null })).status, 200);

    assert.equal(await approve(context.db, id, shown), 'changed');

    assert.equal(await context.peek(`index/rubrics/${id}`), null);
    assert.equal(await context.peek(`items/${id}/listed`), false);
    assert.equal(await context.peek(`owners/${id}`), context.client.uid('Anna'));
  });
});
