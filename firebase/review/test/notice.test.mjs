import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { codeOf, handOver, newShareId, report, reportPerson } from '../../test/support/sharing.mjs';
import { addressOf, knownAddressOf } from '../address.mjs';
import { reviewGroup, run } from './support.mjs';

describe('notice', () => {
  const context = reviewGroup('notice');
  const uid = (role) => context.client.uid(role);
  const code = (role) => codeOf(context.client, role);
  const addressFor = (role) => `${role.toLowerCase()}@example.com`;
  const signIn = (role, more = {}) => context.auth.createUser({ uid: uid(role), email: addressFor(role), emailVerified: true, ...more });
  const signInAnonymously = (role) => context.auth.createUser({ uid: uid(role) });
  const askedOnly = (id) => run(context, 'takedown', ['n'], id);

  /** The statements a run printed: to whom, the lines above the text, and the text. */
  const statementsIn = (said) => [...said.matchAll(/^=== Statement of reasons \((\w+), (\w+)\) for uid "([^"]+)", (.*)([^]*?)\n\n(Subject: [^]*?)\n\n=== End/gm)]
    .map(([, kind, language, to, address, notes, text]) => ({ kind, language, to, address, notes: notes.trim(), text }));
  const onlyStatement = (said) => {
    const statements = statementsIn(said);
    assert.equal(statements.length, 1, said);
    return statements[0];
  };
  const before = (log, first, second) => {
    assert.ok(log.includes(first), first);
    assert.ok(log.includes(second), second);
    assert.ok(log.indexOf(first) < log.indexOf(second), `${first} before ${second}`);
  };
  async function handedOver(from, to) {
    const id = await context.listed(from);
    assert.equal((await context.patch(from, await handOver(context.client, from, to, [id]))).status, 200);
    return id;
  }

  test('a takedown prints the right address and the statement before its question', async () => {
    await signIn('Other');
    await context.listed('Other', { name: 'Presentation' });
    await signIn('Anna');
    const id = await context.listed('Anna');
    const unchanged = await context.everything();

    const { said, log } = await askedOnly(id);

    const { kind, language, to, address, notes, text } = onlyStatement(said);
    assert.deepEqual([kind, language, to, address], ['removal', 'de', uid('Anna'), 'address "anna@example.com"']);
    assert.equal(notes, `Shares in the order of its lines: ${id}`);
    assert.match(text, /- Bewertungsraster "Essay", Land "DE", geteilt am .*\d{4}\nEs ist nicht mehr öffentlich\./);
    assert.ok(!said.includes(addressFor('Other')));
    before(log, '=== End of the statement', 'Take down "Essay"');
    assert.deepEqual(await context.everything(), unchanged);

    await run(context, 'takedown', ['y', context.namespace], id);
    assert.equal(await context.peek(`items/${id}`), null);
  });

  test('a waiting share is not called public', async () => {
    await signIn('Anna');
    const id = await context.waiting('Anna', { country: 'FR' });

    const { text } = onlyStatement((await askedOnly(id)).said);

    assert.match(text, /It can no longer be opened by others\./);
    assert.doesNotMatch(text, /public/);
  });

  test('the publisher with an address gets the statement, a planted owner does not', async () => {
    await signIn('Anna');
    await signIn('Ben');
    const id = await handedOver('Anna', 'Ben');

    const { said } = await askedOnly(id);

    const { to, notes } = onlyStatement(said);
    assert.equal(to, uid('Anna'));
    assert.doesNotMatch(notes, /cannot be proven/);
    assert.match(said, /Current owner of \S+: uid "[^"]+", address "ben@example\.com" \(probably planted, do not send\)/);
  });

  for (const [what, arrange, line] of [
    ['anonymous', () => signInAnonymously('Anna'), /Behind the sharer code: uid "[^"]+", no address: an anonymous sign-in/],
    ['deleted', async () => {}, /Behind the sharer code: uid "[^"]+", no address: there is no sign-in/],
    ['retired', () => context.seed(`publisherUids/${code('Anna')}`, 'retired'), /Behind the sharer code: nobody/],
    ['unknown', () => context.seed(`publisherUids/${code('Anna')}`, null), /Behind the sharer code: nobody/],
  ]) {
    test(`with a publisher who is ${what} the owner gets it, with a warning`, async () => {
      await signIn('Ben');
      const id = await handedOver('Anna', 'Ben');
      await arrange();

      const { said } = await askedOnly(id);

      assert.match(said, line);
      const { to, address, notes } = onlyStatement(said);
      assert.deepEqual([to, address], [uid('Ben'), 'address "ben@example.com"']);
      assert.match(notes, /cannot be proven that this uid shared it/);
      assert.doesNotMatch(said, /planted/);
    });
  }

  test('an owner which names nobody leaves the publisher', async () => {
    await signIn('Anna');
    const id = await context.listed('Anna');
    for (const nobody of [null, 'a/b', 'retired']) {
      await context.seed(`owners/${id}`, nobody);
      const { said } = await askedOnly(id);
      assert.equal(onlyStatement(said).to, uid('Anna'), nobody);
      assert.ok(said.includes(`owners/${id} names nobody.`), nobody);
    }
    await context.seed(`publisherUids/${code('Anna')}`, 'retired');
    const { said } = await askedOnly(id);
    assert.match(said, /There is nobody to send a statement to\./);
    assert.deepEqual(statementsIn(said), []);
  });

  test('a held owner is recognised', async () => {
    await signIn('Anna');
    const id = await context.listed('Anna');
    await report(context.client, 'Reader', id);
    // Held again after the walk released it.
    const hold = async () => {
      await context.seed(`owners/${id}`, `!review!${uid('Anna')}`);
      return 't';
    };

    const { said } = await run(context, 'reports', [hold, 'n']);

    assert.equal(onlyStatement(said).to, uid('Anna'));
    assert.doesNotMatch(said, /names nobody|Current owner/);
  });

  test('the kinds of address', async () => {
    await signIn('Confirmed');
    await signIn('Unconfirmed', { emailVerified: false });
    await signInAnonymously('Anonymous');
    await context.auth.createUser({ uid: uid('Phone'), phoneNumber: '+15555550100' });
    const at = (role) => addressOf(context.auth, uid(role));
    assert.deepEqual(await at('Confirmed'), { kind: 'address', email: 'confirmed@example.com', confirmed: true });
    assert.deepEqual(await at('Unconfirmed'), { kind: 'address', email: 'unconfirmed@example.com', confirmed: false });
    assert.deepEqual(await at('Anonymous'), { kind: 'anonymous' });
    assert.deepEqual(await at('Phone'), { kind: 'none' });
    assert.deepEqual(await at('Nobody'), { kind: 'gone' });
    const provider = { providerData: [{}, { email: 'provider@example.com' }], emailVerified: true };
    assert.equal((await addressOf({ getUser: async () => provider }, 'x')).email, 'provider@example.com');
    assert.deepEqual(await addressOf({ getUser: () => new Promise(() => {}) }, 'x', 10), { kind: 'failed', code: 'timeout' });
  });

  test('only an unconfirmed address gets the "not you" line', async () => {
    for (const [role, emailVerified] of [['Anna', true], ['Ben', false]]) {
      await signIn(role, { emailVerified });
      const { address, text } = onlyStatement((await askedOnly(await context.listed(role, { country: 'FR' }))).said);
      assert.equal(address.endsWith(' NOT CONFIRMED'), !emailVerified);
      assert.equal(text.includes('If this was not you, you can ignore this email.'), !emailVerified);
    }
  });

  for (const [what, getUser, shown] of [
    ['rejects', async () => Promise.reject(Object.assign(new Error('SECRET'), { code: 'auth/insufficient-permission' })), 'auth/insufficient-permission'],
    ['throws', () => { throw new TypeError('SECRET'); }, 'TypeError'],
  ]) {
    test(`a sign-in service which ${what} blocks nothing and is not quoted`, async () => {
      const id = await context.listed('Anna');

      const { said } = await run({ ...context, auth: { getUser } }, 'takedown', ['y', context.namespace], id);

      assert.ok(said.includes(`address NOT looked up (${shown}). Note the uid "${uid('Anna')}" now`));
      assert.equal(onlyStatement(said).to, uid('Anna'));
      assert.doesNotMatch(said, /SECRET/);
      assert.equal(await context.peek(`items/${id}`), null);
    });
  }

  test('a broken or missing item blocks nothing', async () => {
    await signIn('Anna');
    const broken = await context.listed('Anna');
    await context.seed(`items/${broken}`, { payload: '{}', listed: true });
    const gone = newShareId();
    await context.seed(`owners/${gone}`, uid('Anna'));
    for (const id of [broken, gone]) {
      const { said } = await run(context, 'takedown', ['y', context.namespace], id);
      const { language, text } = onlyStatement(said);
      assert.equal(language, 'en');
      assert.ok(text.includes('- [type?] [name?], country [country?], shared on [date?]'));
      assert.match(said, /^Done\.$/m);
      assert.equal(await context.peek(`owners/${id}`), null);
    }
  });

  test('a statement which cannot be built leaves the address and the takedown', async () => {
    await signIn('Anna');
    const id = await context.listed('Anna');
    await report(context.client, 'Reader', id);
    let refused = false;
    // Only the statement reads the reports of a single id.
    const failing = (path) => {
      if (path !== `shared/v1/reports/${id}`) return context.db.ref(path);
      refused = true;
      return { get: async () => Promise.reject(Object.assign(new Error('SECRET'), { code: 'PERMISSION' })) };
    };

    const { said, asked } = await run({ ...context, db: { ref: failing } }, 'reports', ['t', 'n']);

    assert.ok(refused);
    assert.match(said, /address "anna@example\.com"\nStatement not printed \(PERMISSION\): use templates\/\./);
    assert.doesNotMatch(said, /SECRET/);
    assert.match(asked[1], /^Take down/);
  });

  test('the source names a report only when one is on file', async () => {
    await signIn('Anna');
    const sourceOf = async (id) => /We decided this (.*?)\. A person/.exec(onlyStatement((await askedOnly(id)).said).text)[1];
    const id = await context.listed('Anna', { country: 'FR' });
    await context.seed(`reports/${id}/old`, { reason: 'person', at: 1 });
    assert.equal(await sourceOf(id), '[after a notice we received / in our own check]');

    await report(context.client, 'Reader', id);
    assert.equal(await sourceOf(id), 'after a report we received about your sharing');

    const second = await context.listed('Anna', { country: 'FR' });
    assert.match(await sourceOf(second), /^\[/);
    await reportPerson(context.client, 'Reader', id, { by: code('Anna') });
    assert.equal(await sourceOf(second), 'after a report we received about your sharing');
  });

  test('a ban lists the shares of the code in one statement, before its question', async () => {
    await signIn('Other');
    await context.listed('Other');
    await signIn('Anna');
    const ids = [await context.listed('Anna', { name: 'First' }), await context.listed('Anna', { name: 'Second' })].sort();

    const { said, log } = await run(context, 'ban', ['n'], code('Anna'));

    const { kind, to, notes, text } = onlyStatement(said);
    assert.deepEqual([kind, to], ['ban', uid('Anna')]);
    assert.equal(notes, `Shares in the order of its lines: ${ids.join(' ')}`);
    assert.ok(text.includes('"First"') && text.includes('"Second"'));
    before(log, '=== End of the statement', 'Ban "');
  });

  test('a ban uses the labels of a removal for the publisher and the owner', async () => {
    await signIn('Ben');
    const id = await handedOver('Anna', 'Ben');
    const own = await context.listed('Anna');

    const unproven = onlyStatement((await run(context, 'ban', ['n', 'n'], code('Anna'))).said);
    assert.equal(unproven.to, uid('Ben'));
    assert.match(unproven.notes, new RegExp(`lines: ${id}\nIt cannot be proven`));

    await signIn('Anna');
    const { said } = await run(context, 'ban', ['n', 'n'], code('Anna'));
    const proven = onlyStatement(said);
    assert.equal(proven.to, uid('Anna'));
    assert.ok(proven.notes.includes(id) && proven.notes.includes(own));
    assert.match(said, /Current owner: uid "[^"]+", address "ben@example\.com" \(probably planted, do not send\)/);
  });

  test('a ban without a share has a placeholder, and a retired code looks nothing up', async () => {
    await signIn('Anna');
    await context.stopSharing('Anna', await context.listed('Anna'));
    const { language, text } = onlyStatement((await run(context, 'ban', ['n'], code('Anna'))).said);
    assert.equal(language, 'en');
    assert.match(text, /\[the shares which led to this\]/);

    await context.seed(`publisherUids/${code('Anna')}`, 'retired');
    const auth = { getUser: () => assert.fail('looked up') };
    assert.match((await run({ ...context, auth }, 'ban', [], code('Anna'))).said, /Nobody to ban\.$/);
  });

  test('take all down writes one statement per owner, and says what was not removed', async () => {
    const [first, second, others] = ['A', 'B', 'C'].map((letter) => letter.repeat(22));
    for (const id of [first, second, others]) await context.listed('Anna', { id });
    assert.equal((await context.patch('Anna', await handOver(context.client, 'Anna', 'Ben', [others]))).status, 200);
    await signIn('Ben');
    await signIn('Cleo');
    await context.seed(`publisherUids/${code('Anna')}`, null);
    for (const id of [first, second]) await context.seed(`owners/${id}`, uid('Cleo'));
    await reportPerson(context.client, 'Reader', first, { by: code('Anna') });
    const publishAgain = async () => {
      await context.seed(`items/${second}/createdAt`, 1);
      return 'n';
    };

    const { said, log } = await run(context, 'reports', ['t', 'y', publishAgain, 'n', context.namespace]);

    const removals = statementsIn(said).filter(({ kind }) => kind === 'removal');
    assert.deepEqual(removals.map(({ to }) => to), [uid('Cleo'), uid('Ben')]);
    assert.ok(removals[0].notes.startsWith(`Shares in the order of its lines: ${first} ${second}\n`));
    assert.ok(removals[1].notes.startsWith(`Shares in the order of its lines: ${others}\n`));
    before(log, '=== End of the statement', 'Take down all 3 shares');
    assert.ok(said.includes(`Not removed: ${second} ${first}. Take these lines out before you send.`));
    assert.equal(await context.peek(`items/${others}`), null);
  });

  test('a uid is looked up once in a run', async () => {
    await signIn('Anna');
    const ids = [await context.listed('Anna'), await context.listed('Anna')];
    for (const id of ids) await report(context.client, 'Reader', id);
    const asked = [];
    const auth = { getUser: (id) => (asked.push(id), context.auth.getUser(id)) };

    const { said } = await run({ ...context, auth }, 'reports', ['t', 'y', 'n', context.namespace, 't', 'n']);

    assert.equal(statementsIn(said).length, 3);
    assert.deepEqual(asked, [uid('Anna')]);
  });

  test('a failed lookup is asked again in the same run, a timeout is not', async () => {
    const user = { email: 'anna@example.com', emailVerified: true, providerData: [] };
    let asked = 0;
    const recovering = { auth: { getUser: async () => {
      asked += 1;
      if (asked === 1) throw Object.assign(new Error(), { code: 'auth/internal-error' });
      return user;
    } } };
    assert.deepEqual(await knownAddressOf(recovering, 'x'), { kind: 'failed', code: 'auth/internal-error' });
    assert.equal((await knownAddressOf(recovering, 'x')).kind, 'address');
    assert.equal((await knownAddressOf(recovering, 'x')).kind, 'address');
    assert.equal(asked, 2);

    let waited = 0;
    const dead = { auth: { getUser: () => (waited += 1, new Promise(() => {})) } };
    for (let time = 0; time < 2; time += 1) {
      assert.deepEqual(await knownAddressOf(dead, 'x', 10), { kind: 'failed', code: 'timeout' });
    }
    assert.equal(waited, 1);
  });

  test('the walks print on a removal only', async () => {
    await signIn('Anna');
    const id = await context.listed('Anna');
    await report(context.client, 'Reader', id);
    await context.waiting('Ben');
    const auth = { getUser: () => assert.fail('looked up') };
    const silent = { ...context, auth };

    for (const [command, answers] of [['list', []], ['review', ['s']], ['reports', ['s']], ['reports', ['d', context.namespace]]]) {
      assert.doesNotMatch((await run(silent, command, answers)).said, /Behind the sharer code|Statement/, command);
    }
    assert.match((await run(context, 'review', ['r', 'n'])).said, /Behind the sharer code/);
  });
});
