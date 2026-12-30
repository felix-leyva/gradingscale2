import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { newShareId, report } from '../../test/support/sharing.mjs';
import { readQueue } from '../database.mjs';
import { MAX_REPORTS } from '../show.mjs';
import { reviewGroup, run } from './support.mjs';

const item = (createdAt, listed = false) => ({ type: 'rubrics', meta: { country: 'DE', name: 'Essay' }, payload: '{}', v: 1, createdAt, listed });

describe('queue', () => {
  const context = reviewGroup('queue');

  test('an empty database', async () => {
    assert.deepEqual(await readQueue(context.db), { pending: [], unlisted: [], reported: [], earlier: [], held: [] });
    assert.match((await run(context, 'list')).said, /Nothing to look at/);
    assert.match((await run(context, 'review')).said, /End of the queue/);
  });

  test('pending is ordered oldest first, ties by id, and keeps an entry without an item', async () => {
    const [a, b, c] = [newShareId(), newShareId(), newShareId()].sort();
    for (const [id, createdAt] of [[a, 300], [b, 100], [c, 100]]) await context.seed(`pending/${id}`, { type: 'rubrics', country: 'DE', name: 'x', createdAt });

    assert.deepEqual((await readQueue(context.db)).pending, [b, c, a]);
    assert.match((await run(context, 'list')).said, new RegExp(`pending  ${b}  no item`));
  });

  test('unlisted: listed false, with an owner, in neither index nor pending', async () => {
    const unlisted = newShareId();
    const [listed, removed, waiting] = [await context.listed('Anna'), newShareId(), await context.waiting('Ben')];
    await context.seed(`index/rubrics/${listed}`, null);
    await context.seed(`owners/${removed}`, 'someone');
    await context.seed(`items/${unlisted}`, item(5));
    await context.seed(`owners/${unlisted}`, 'someone');

    const queue = await readQueue(context.db);

    assert.deepEqual(queue.unlisted, [unlisted]);
    assert.deepEqual(queue.pending, [waiting]);
    const { asked } = await run(context, 'review', ['s', 's']);
    assert.match(asked[0], /\[a\]pprove/);
    assert.doesNotMatch(asked[1], /\[a\]pprove/);
    assert.ok(asked[1].includes(unlisted));
  });

  test('a report counts from the creation of the item on, and not for an item that is gone', async () => {
    const [id, gone] = [newShareId(), newShareId()];
    await context.seed(`items/${id}`, item(1000, true));
    await context.seed(`reports/${id}/early`, { reason: 'earlier item', at: 999 });
    await context.seed(`reports/${id}/same`, { reason: 'same instant', at: 1000 });
    await context.seed(`reports/${id}/late`, { reason: 'later', at: 2000 });
    await context.seed(`reports/${gone}/x`, { reason: 'gone', at: 5000 });

    const { reported } = await readQueue(context.db);

    assert.deepEqual(reported.map((entry) => entry.id), [id]);
    assert.deepEqual(reported[0].reports.map((report) => report.reason), ['later', 'same instant']);
    assert.match((await run(context, 'list')).said, /reported .* reports: 2$/m);
  });

  test('reports which name a person come first, older ones about an earlier item do not count', async () => {
    const [spam, outdated, named] = [newShareId(), newShareId(), newShareId()].sort();
    for (const id of [spam, outdated, named]) await context.seed(`items/${id}`, item(1000, true));
    await context.seed(`reports/${spam}/u`, { reason: 'offensive', at: 2000 });
    await context.seed(`reports/${outdated}/early`, { reason: 'person', at: 999 });
    await context.seed(`reports/${outdated}/late`, { reason: 'other', at: 2000 });
    await context.seed(`reports/${named}/a`, { reason: 'other', at: 3000 });
    await context.seed(`reports/${named}/b`, { reason: 'person', at: 2000 });

    const { reported } = await readQueue(context.db);

    assert.deepEqual(reported.map((entry) => entry.id), [named, spam, outdated]);
  });

  test('reports offers takedown or skip, and prints a capped number of reports', async () => {
    const id = newShareId();
    await context.seed(`items/${id}`, item(1, true));
    for (let user = 0; user < MAX_REPORTS + 3; user += 1) await context.seed(`reports/${id}/u${user}`, { reason: `reason ${user}`, at: 10 + user });

    const skipped = await run(context, 'reports', ['k', 'a', 's']);

    assert.equal(skipped.said.match(/reason \d+/g).length, MAX_REPORTS);
    assert.match(skipped.said, /and 3 older/);
    assert.equal(skipped.asked.length, 3);
    assert.ok(await context.peek(`items/${id}`));
    await run(context, 'reports', ['t', 'y', context.namespace]);
    assert.equal(await context.peek(`items/${id}`), null);
    assert.equal(await context.peek(`reports/${id}`), null);
  });

  test('a share published again while the reports are walked is not shown with the reports of the old one', async () => {
    const [first, second] = [newShareId(), newShareId()].sort();
    for (const id of [first, second]) {
      await context.listed('Anna', { id });
      await report(context.client, 'Reader', id);
    }
    const publishAgain = async () => {
      assert.equal((await context.stopSharing('Anna', second)).status, 200);
      await context.listed('Anna', { id: second });
      return 's';
    };

    const { asked, said } = await run(context, 'reports', [publishAgain]);

    assert.equal(asked.length, 1);
    assert.ok(!said.includes(second));
    assert.match(said, /End of the reports/);
    assert.ok(await context.peek(`reports/${second}`));
  });

  test('an item that says listed false but is in the index is not unlisted', async () => {
    const id = newShareId();
    await context.seed(`items/${id}`, item(5));
    await context.seed(`owners/${id}`, 'someone');
    await context.seed(`index/rubrics/${id}`, { country: 'DE', name: 'Essay', createdAt: 5 });

    assert.deepEqual((await readQueue(context.db)).unlisted, []);
  });
});
