import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { report } from '../../test/support/sharing.mjs';
import { MAX_REPORTS } from '../show.mjs';
import { reviewGroup, run } from './support.mjs';

describe('earlier', () => {
  const context = reviewGroup('earlier');
  const MENU = '\n[d]ismiss [s]kip [q]uit> ';

  /** A report as the app sends it: the server sets its time. */
  async function complain(reader, id, reason = 'person') {
    const response = await report(context.client, reader, id, { reason, at: { '.sv': 'timestamp' } });
    assert.equal(response.status, 200);
  }

  async function stop(role, id) {
    assert.equal((await context.stopSharing(role, id)).status, 200);
  }

  /** A share which was reported and then stopped by its author: the report stays on the server. */
  async function goneShare(role, reason, options = {}) {
    const id = await context.listed(role, options);
    await complain('Reader', id, reason);
    await stop(role, id);
    return id;
  }

  /** As `goneShare`, with another share under the id since. */
  async function replacedShare(role, reason) {
    const id = await goneShare(role, reason);
    await context.listed(role, { id });
    return id;
  }

  const reporters = async (id) => Object.keys((await context.peek(`reports/${id}`)) ?? {}).sort();
  const uid = (role) => context.client.uid(role);

  test('list names the reports about shares which are gone or replaced, and writes nothing', async () => {
    const live = await context.listed('Live');
    await complain('Reader', live);
    const gone = await goneShare('Anna');
    const replaced = await replacedShare('Ben', 'other');
    await complain('Reader2', replaced);
    const before = await context.everything();

    const { said, asked } = await run(context, 'list');

    const lines = said.split('\n');
    assert.ok(lines.includes(`reported-earlier  ${gone}  the item is gone  reports: 1`), said);
    assert.ok(lines.includes(`reported-earlier  ${replaced}  the item was replaced  reports: 1`), said);
    assert.match(said, new RegExp(`^reported  ${replaced}  .* reports: 1$`, 'm'));
    assert.match(said, new RegExp(`^reported  ${live}  .* reports: 1$`, 'm'));
    assert.equal(lines.length, 4);
    assert.doesNotMatch(said, /Nothing to look at/);
    assert.deepEqual(asked, []);
    assert.deepEqual(await context.everything(), before);
  });

  test('reports walks them after the live ones, those naming a person first, with dismiss, skip and quit only', async () => {
    // The one which names nobody has the id which sorts first.
    const goneSpam = await goneShare('Anna', 'offensive', { id: 'A'.repeat(22) });
    const goneNamed = await goneShare('Ben', 'person', { id: 'B'.repeat(22) });
    const live = await context.listed('Live');
    await complain('Reader', live, 'other');
    const before = await context.everything();

    // Neither a takedown nor a ban: every other letter asks again.
    const { asked, said, unused } = await run(context, 'reports', ['s', 't', 'b', 's', 's']);

    assert.deepEqual(unused, []);
    assert.equal(asked.length, 5);
    assert.ok(asked[0].includes(live));
    for (const prompt of asked.slice(1, 4)) assert.equal(prompt, `earlier share ${goneNamed}${MENU}`);
    assert.equal(asked[4], `earlier share ${goneSpam}${MENU}`);
    assert.match(said, new RegExp(`--- ${goneNamed}: reports about an earlier share \\(the item is gone\\)\\nreports: 1\\n  \\S+ "person"`));
    assert.match(said, /End of the reports/);
    assert.deepEqual(await context.everything(), before);
  });

  test('q ends the walk', async () => {
    await goneShare('Anna');
    await goneShare('Ben');

    const { asked } = await run(context, 'reports', ['q']);

    assert.equal(asked.length, 1);
  });

  test('dismiss removes the earlier reports only, and not the one about the current item', async () => {
    const id = await replacedShare('Anna');
    await complain('Reader2', id);

    // The live report is skipped, the earlier one dismissed.
    const { said, asked } = await run(context, 'reports', ['s', 'd', context.namespace]);

    assert.match(said, /the item was replaced/);
    assert.match(said, /^Dismissed: 1\.$/m);
    assert.ok(!asked.some((prompt) => prompt.startsWith('Ban ')));
    assert.deepEqual(await reporters(id), [uid('Reader2')]);
    assert.ok(await context.peek(`items/${id}`));
  });

  test('dismiss of the live reports leaves the earlier ones for their own step', async () => {
    const id = await replacedShare('Anna');
    await complain('Reader2', id);

    await run(context, 'reports', ['d', context.namespace, 's']);

    assert.deepEqual(await reporters(id), [uid('Reader')]);
  });

  test('a report written while the earlier ones are shown stays, also one written over a shown one', async () => {
    const id = await replacedShare('Anna');
    const meanwhile = async () => {
      await complain('Reader', id);
      await complain('Reader2', id);
      return 'd';
    };

    const { said } = await run(context, 'reports', [meanwhile, context.namespace]);

    assert.match(said, /Dismissed: 0\. Kept 1, written anew since it was shown\./);
    assert.deepEqual(await reporters(id), [uid('Reader'), uid('Reader2')].sort());
  });

  test('a report about a share published again while the earlier ones are shown stays', async () => {
    const id = await goneShare('Anna');
    const meanwhile = async () => {
      await context.listed('Ben', { id });
      await complain('Reader2', id);
      return 'd';
    };

    await run(context, 'reports', [meanwhile, context.namespace]);

    assert.deepEqual(await reporters(id), [uid('Reader2')]);
  });

  test('a report at the creation of the item is about it, one a millisecond before is not', async () => {
    const id = await context.listed('Anna');
    const createdAt = await context.createdAt(id);
    await context.seed(`reports/${id}/at`, { reason: 'other', at: createdAt });
    await context.seed(`reports/${id}/before`, { reason: 'other', at: createdAt - 1 });

    await run(context, 'reports', ['s', 'd', context.namespace]);

    assert.deepEqual(await reporters(id), ['at']);
  });

  test('earlier reports past the cap stay after dismiss, and database text is escaped', async () => {
    const id = await goneShare('Anna');
    await context.seed(`reports/${id}`, null);
    for (let user = 0; user < MAX_REPORTS + 1; user += 1) await context.seed(`reports/${id}/u${user}`, { reason: 'bad\u001b\u202e', at: 1000 + user });

    const { said } = await run(context, 'reports', ['d', context.namespace]);

    assert.doesNotMatch(said, /[\u001b\u202e]/);
    assert.match(said, /and 1 older/);
    assert.deepEqual(await reporters(id), ['u0']);
  });

  test('a takedown in the live walk removes them too, and leaves no step for them', async () => {
    const id = await replacedShare('Anna');
    await complain('Reader2', id);

    const { asked, unused } = await run(context, 'reports', ['t', 'y', 'n', context.namespace]);

    assert.deepEqual(unused, []);
    assert.ok(!asked.some((prompt) => prompt.startsWith('earlier share')));
    assert.equal(await context.peek(`reports/${id}`), null);
  });

  test('takedown of the id shows and removes them', async () => {
    const id = await goneShare('Anna');

    const { said } = await run(context, 'takedown', ['y', context.namespace], id);

    assert.match(said, /also under: reports/);
    assert.equal(await context.peek(`reports/${id}`), null);
  });
});
