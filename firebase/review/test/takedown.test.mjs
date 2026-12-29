import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { codeOf, newShareId, report, reportPerson } from '../../test/support/sharing.mjs';
import { takeDown } from '../database.mjs';
import { reviewGroup, run } from './support.mjs';

describe('takedown', () => {
  const context = reviewGroup('takedown');
  const places = (id, uid) => [
    `items/${id}`, `index/gradeScales/${id}`, `index/rubrics/${id}`, `pending/${id}`, `owners/${id}`, `reports/${id}`, `personReports/${id}`, `byOwner/${uid}/${id}`,
  ];
  const assertGone = async (id, uid) => {
    for (const place of places(id, uid)) assert.equal(await context.peek(place), null, place);
  };

  test('a rejected share is gone everywhere, the neighbour stays and the id can be used again', async () => {
    const neighbour = await context.waiting('Other');
    const id = await context.waiting('Anna');
    await report(context.client, 'Reader', id);
    for (const [owner, share] of [['Other', neighbour], ['Anna', id]]) {
      const response = await reportPerson(context.client, 'Reader', share, { by: codeOf(context.client, owner) });
      assert.equal(response.status, 200);
    }
    const kept = await context.peek(`items/${neighbour}`);
    const keptReports = await context.peek(`personReports/${neighbour}`);

    assert.equal(await takeDown(context.db, id, await context.createdAt(id)), 'done');

    await assertGone(id, context.client.uid('Anna'));
    assert.deepEqual(await context.peek(`items/${neighbour}`), kept);
    assert.ok(await context.peek(`pending/${neighbour}`));
    assert.ok(keptReports);
    assert.deepEqual(await context.peek(`personReports/${neighbour}`), keptReports);
    assert.equal(await context.waiting('Anna', { id }), id);
  });

  test('a listed share of a signed-in owner', async () => {
    const id = await context.listed('Anna', { type: 'gradeScales' });

    assert.equal(await takeDown(context.db, id, await context.createdAt(id)), 'done');

    await assertGone(id, context.client.uid('Anna'));
  });

  test('takedown by id cleans what is left of an item that is gone', async () => {
    const id = newShareId();
    await context.seed(`index/rubrics/${id}`, { country: 'DE', name: 'Left over', createdAt: 1 });
    await context.seed(`reports/${id}/someone`, { reason: 'person', at: 1 });
    await context.seed(`personReports/${id}/someone`, { by: codeOf(context.client, 'Anna'), reason: 'person', at: 1 });

    const { said } = await run(context, 'takedown', ['y', context.namespace], id);

    assert.match(said, /there is no item/);
    assert.match(said, /also under: index\/rubrics, reports, personReports/);
    await assertGone(id, 'someone');
  });

  test('an item made by the admin, without an owner', async () => {
    const id = newShareId();
    await context.seed(`items/${id}`, { type: 'rubrics', meta: { country: 'DE', name: 'Curated' }, payload: '{}', v: 1, createdAt: 1, listed: true });

    assert.equal(await takeDown(context.db, id, 1), 'done');

    await assertGone(id, 'nobody');
  });

  test('nothing under the id asks nothing', async () => {
    const { asked, said } = await run(context, 'takedown', [], newShareId());

    assert.deepEqual(asked, []);
    assert.match(said, /Nothing is stored/);
  });

  test('only y takes down: any other answer changes nothing and asks no name', async () => {
    const [first, second] = [await context.waiting('Anna'), await context.waiting('Ben')];
    for (const id of [first, second]) await report(context.client, 'Reader', id);
    const before = await context.everything();

    for (const [command, answers, id] of [
      ['review', ['r', 'n', 'r', '']],
      ['reports', ['t', 'n', 't', '']],
      ['takedown', ['n'], first],
      ['takedown', [''], first],
      ['takedown', ['yes'], first],
    ]) {
      const { asked, unused } = await run(context, command, [...answers], id);

      assert.equal(unused.length, 0, command);
      assert.equal(asked.length, answers.length, command);
      assert.ok(!asked.some((prompt) => prompt.includes('about to write')), command);
      assert.deepEqual(await context.everything(), before, command);
    }
  });
});
