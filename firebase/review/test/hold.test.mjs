import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { handOver, publication, removal } from '../../test/support/sharing.mjs';
import { approve, HOLD, hold, release, takeDown, underHold } from '../database.mjs';
import { reviewGroup, run } from './support.mjs';

describe('hold', () => {
  const context = reviewGroup('hold');

  test('while held, no client can change the share', async () => {
    const id = await context.waiting('Anna');
    const uid = context.client.uid('Anna');
    const handed = await handOver(context.client, 'Anna', 'Ben', [id]);
    const again = (role) => publication(context.client, role, { id, anonymous: true });
    const attempts = {
      'stop sharing': () => context.patch('Anna', removal(uid, id)),
      'delete pending': () => context.patch('Anna', { [`pending/${id}`]: null }),
      'publish again': async () => context.patch('Anna', await again('Anna')),
      'publish by another': async () => context.patch('Ben', await again('Ben')),
      'hand over': () => context.patch('Anna', handed),
    };
    await context.client.seed(`/shared/v1/rate/${uid}`, null);

    assert.equal(await hold(context.db, id), uid);
    for (const [name, attempt] of Object.entries(attempts)) assert.equal((await attempt()).status, 401, name);
    await release(context.db, id);

    assert.equal(await context.peek(`owners/${id}`), uid);
    // Control: the same requests pass once the hold has ended, publishing again after a removal.
    const allowed = async (name, attempt) => assert.equal((await attempt()).status, 200, name);
    await allowed('delete pending', attempts['delete pending']);
    await allowed('hand over', attempts['hand over']);
    await allowed('stop sharing', () => context.stopSharing('Ben', id));
    await allowed('publish by another', attempts['publish by another']);
    await allowed('stop sharing', () => context.stopSharing('Ben', id));
    await allowed('publish again', attempts['publish again']);
  });

  test('a refused or failed write restores the owner', async () => {
    const id = await context.waiting('Anna');
    const shown = await context.createdAt(id);
    const before = await context.everything();

    assert.equal(await underHold(context.db, id, shown, () => null), 'changed');
    await assert.rejects(underHold(context.db, id, shown, () => {
      throw new Error('no');
    }), /no/);

    assert.deepEqual(await context.everything(), before);
  });

  for (const [label, owner] of [['a dot', 'a.b'], ['slashes', 'a/b/c'], ['brackets', 'a[0]#$'], ['a control character', 'a\u0001b'], ['nothing', ''], ['a forged hold', `${HOLD}victim`], ['another uid', 'someone-else']]) {
    test(`an owner value with ${label}, set after the share was shown`, async () => {
      const approved = await context.waiting('Anna');
      const rejected = await context.waiting('Ben');
      const shown = { approved: await context.createdAt(approved), rejected: await context.createdAt(rejected) };
      await context.setOwner('Anna', approved, owner);
      await context.setOwner('Ben', rejected, owner);

      assert.equal(await approve(context.db, approved, shown.approved), 'done');
      assert.equal(await takeDown(context.db, rejected, shown.rejected), 'done');

      assert.equal(await context.peek(`owners/${approved}`), owner);
      assert.equal(await context.peek(`items/${approved}/listed`), true);
      for (const place of [`items/${rejected}`, `pending/${rejected}`, `owners/${rejected}`]) assert.equal(await context.peek(place), null, place);
    });
  }

  test('list reports a crashed hold and leaves it', async () => {
    const id = await context.waiting('Anna');
    await hold(context.db, id);

    const { said, asked } = await run(context, 'list');

    assert.match(said, new RegExp(`pending\\+held  ${id}`));
    assert.deepEqual(asked, []);
    assert.equal(await context.peek(`owners/${id}`), `${HOLD}${context.client.uid('Anna')}`);
  });

  for (const command of ['review', 'reports', 'takedown']) {
    test(`${command} releases a crashed hold on a listed item first, after the name was typed`, async () => {
      const id = await context.listed('Anna');
      await hold(context.db, id);
      assert.equal((await context.stopSharing('Anna', id)).status, 401);

      await assert.rejects(run(context, command, ['wrong'], '0'.repeat(22)), /Nothing was written/);
      assert.equal(await context.peek(`owners/${id}`), `${HOLD}${context.client.uid('Anna')}`);
      await run(context, command, [context.namespace], '0'.repeat(22));

      assert.equal((await context.patch('Anna', await handOver(context.client, 'Anna', 'Ben', [id]))).status, 200);
      assert.equal((await context.stopSharing('Ben', id)).status, 200);
    });
  }

  test('releasing an owner that is not held changes nothing', async () => {
    const id = await context.waiting('Anna');

    await release(context.db, id);

    assert.equal(await context.peek(`owners/${id}`), context.client.uid('Anna'));
  });
});
