import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { codeOf, handOver, newShareId, report, reportPerson, retirement } from '../../test/support/sharing.mjs';
import { readPeople, sharesOf } from '../people.mjs';
import { commands, confirmation } from '../review.mjs';
import { MAX_REPORTS } from '../show.mjs';
import { reviewGroup, run } from './support.mjs';

describe('people', () => {
  const context = reviewGroup('people');

  const uid = (role) => context.client.uid(role);
  const code = (role) => codeOf(context.client, role);
  const esc = (text) => text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const banQuestion = (user) => new RegExp(`^Ban "${esc(user)}", named by `);

  async function accuse(reader, owner, id, reason = 'person') {
    const response = await reportPerson(context.client, reader, id, { by: code(owner), reason });
    assert.equal(response.status, 200);
  }

  const seedReport = (id, reporter, by, at, reason = 'other') => context.seed(`personReports/${id}/${reporter}`, { by, reason, at });

  /** One share in each place a code can be found in, after one of another code in each. */
  async function everywhere(role) {
    const indexed = await context.listed(role);
    const waiting = await context.waiting(role, { type: 'gradeScales' });
    const unlisted = await context.waiting(role);
    await context.seed(`pending/${unlisted}`, null);
    const handMade = await context.listed(role);
    await context.seed(`index/rubrics/${handMade}`, null);
    await accuse('Reader', role, handMade);
    return [indexed, waiting, unlisted, handMade].sort();
  }

  /** Anna shares, then hands over to Ben: the code stays Anna's, the owner is Ben. */
  async function handedOver() {
    const id = await context.listed('Anna');
    assert.equal((await context.patch('Anna', await handOver(context.client, 'Anna', 'Ben', [id]))).status, 200);
    await accuse('Reader', 'Anna', id);
    return id;
  }

  const assertDown = async (id) => {
    for (const place of [`items/${id}`, `owners/${id}`, `personReports/${id}`]) assert.equal(await context.peek(place), null, place);
  };

  test('the shares of a code are those of the index, pending, unlisted and person reports, and no others', async () => {
    const others = await everywhere('Other');
    const own = await everywhere('Anna');
    // A report under an id whose item is by another code now does not make it a share of this one.
    await seedReport(others[0], 'late', code('Anna'), 1);

    assert.deepEqual(await sharesOf(context.db, code('Anna')), own);
    assert.deepEqual(await sharesOf(context.db, code('Other')), others);
    assert.deepEqual(await sharesOf(context.db, code('Nobody')), []);
  });

  test('list shows the codes with person reports, those naming a person first', async () => {
    const [spam, named] = [await context.listed('Other'), await context.listed('Anna')];
    await accuse('Reader', 'Other', spam, 'offensive');
    await accuse('Reader', 'Anna', named, 'other');
    await accuse('Reader2', 'Anna', named, 'person');
    const before = await context.everything();

    const { asked, said } = await run(context, 'list');

    assert.deepEqual(asked, []);
    assert.deepEqual(said.split('\n'), [`person-reported  ${code('Anna')}  reports: 2`, `person-reported  ${code('Other')}  reports: 1`]);
    assert.deepEqual(await context.everything(), before);
  });

  test('a report stays listed when its item is gone or replaced, and says so', async () => {
    const [gone, replaced, same] = [await context.listed('Anna'), await context.listed('Anna'), await context.listed('Anna')];
    for (const id of [gone, replaced, same]) await accuse('Reader', 'Anna', id);
    assert.equal((await context.stopSharing('Anna', gone)).status, 200);
    assert.equal((await context.stopSharing('Anna', replaced)).status, 200);
    await context.listed('Ben', { id: replaced });

    const { said, asked } = await run(context, 'reports', ['s']);

    assert.match(said, new RegExp(`share ${gone} \\(the item is gone\\)`));
    assert.match(said, new RegExp(`share ${replaced} \\(the item was replaced\\)`));
    assert.match(said, new RegExp(`share ${same}$`, 'm'));
    assert.match(asked[0], /shares: 1\n\[t\]ake all down \[d\]ismiss/);
    assert.equal((await readPeople(context.db))[0].reports.length, 3);
  });

  test('reports about items and people are walked together, those naming a person first', async () => {
    const [spamItem, namedItem, spamPerson, namedPerson] = [
      await context.listed('A'), await context.listed('B'), await context.listed('C'), await context.listed('D'),
    ];
    await report(context.client, 'Reader', spamItem, { reason: 'offensive', at: { '.sv': 'timestamp' } });
    await report(context.client, 'Reader', namedItem);
    await accuse('Reader', 'C', spamPerson, 'offensive');
    await accuse('Reader', 'D', namedPerson);

    const { asked } = await run(context, 'reports', ['s', 's', 's', 's']);

    assert.deepEqual(
      asked.map((prompt) => prompt.split('\n')[0].match(new RegExp([namedItem, code('D'), spamItem, code('C')].join('|')))?.[0]),
      [namedItem, code('D'), spamItem, code('C')],
    );
  });

  test('a person report prints database text escaped and a capped number of reports, those naming a person first', async () => {
    const id = await context.listed('Anna', { name: 'Essay\u001b[2J' });
    for (let user = 0; user < MAX_REPORTS + 2; user += 1) await seedReport(id, `u${user}`, code('Anna'), 1000 + user, `reason ${user}\u001b\u202e`);
    await seedReport(id, 'old', code('Anna'), 1, 'person');

    const { said } = await run(context, 'reports', ['q']);

    assert.doesNotMatch(said, /[\u001b\u202e]/);
    assert.equal(said.match(/reason \d+/g).length, MAX_REPORTS - 1);
    assert.match(said, /reports about the person: 23\n  \S+ "person"/);
    assert.match(said, /and 3 more/);
  });

  test('dismiss removes the shown person reports only, skip keeps them', async () => {
    const [id, other] = [await context.listed('Anna'), await context.listed('Other')];
    await accuse('Reader', 'Anna', id);
    await accuse('Reader', 'Other', other, 'other');
    await report(context.client, 'Reader', id);
    const before = await context.everything();

    const skipped = await run(context, 'reports', ['s', 's', 's']);
    assert.deepEqual(skipped.unused, []);
    assert.deepEqual(await context.everything(), before);

    // Anna's person reports come before the report of her share: dismissed. The share and Other are skipped.
    await run(context, 'reports', ['d', context.namespace, 's', 's']);

    assert.equal(await context.peek(`personReports/${id}`), null);
    assert.deepEqual(await context.peek(`personReports/${other}`), before.personReports[other]);
    assert.deepEqual(await context.peek(`reports/${id}`), before.reports[id]);
    assert.ok(await context.peek(`items/${id}`));
  });

  test('dismiss removes the shown item reports only, and leaves person reports', async () => {
    const id = await context.listed('Anna');
    await report(context.client, 'Reader', id);
    await accuse('Reader', 'Anna', id);
    const about = await context.peek(`personReports/${id}`);

    await run(context, 'reports', ['s', 'd', context.namespace]);

    assert.equal(await context.peek(`reports/${id}`), null);
    assert.deepEqual(await context.peek(`personReports/${id}`), about);
  });

  test('dismiss keeps a report written over a shown one meanwhile, and one which arrived later', async () => {
    const id = await context.listed('Anna');
    for (let user = 0; user < 2; user += 1) await seedReport(id, `u${user}`, code('Anna'), 1000 + user);
    const rewrite = async () => {
      await seedReport(id, 'u1', code('Anna'), 9000, 'person');
      await seedReport(id, 'u2', code('Anna'), 9001);
      return 'd';
    };

    const { said } = await run(context, 'reports', [rewrite, context.namespace]);

    assert.match(said, /^Dismissed: 1\. Kept 1, written anew since it was shown\.$/m);
    assert.deepEqual(Object.keys(await context.peek(`personReports/${id}`)), ['u1', 'u2']);
  });

  test('a report past the cap stays after dismiss', async () => {
    const id = await context.listed('Anna');
    for (let user = 0; user < MAX_REPORTS + 1; user += 1) await seedReport(id, `u${user}`, code('Anna'), 1000 + user);

    await run(context, 'reports', ['d', context.namespace]);

    // The oldest is the one which was not printed.
    assert.deepEqual(Object.keys(await context.peek(`personReports/${id}`)), ['u0']);
  });

  test('after a hand-over ban asks for both uids, each with its source, and removes nothing', async () => {
    const id = await handedOver();
    await context.listed('Other');
    const before = await context.everything();

    const { asked, said } = await run(context, 'ban', ['y', context.namespace, 'y'], code('Anna'));

    assert.match(asked[0], banQuestion(uid('Anna')));
    assert.ok(asked[0].includes(`publisherUids/${code('Anna')} (behind the code)`));
    assert.match(asked[2], banQuestion(uid('Ben')));
    assert.ok(asked[2].includes(`owners/${id} (current owner)`));
    assert.match(said, /A ban removes nothing/);
    assert.deepEqual(await context.banned(), { [uid('Anna')]: true, [uid('Ben')]: true });
    assert.deepEqual(await context.everything(), before);
  });

  test('a uid named twice is asked for once, with every place', async () => {
    const [a, b] = [await context.listed('Anna'), await context.listed('Anna')].sort();

    const { asked } = await run(context, 'ban', ['y', context.namespace], code('Anna'));

    assert.equal(asked.length, 2);
    assert.ok(asked[0].includes(`behind the code) and owners/${a} (current owner) and owners/${b} (current owner)`));
  });

  test('each confirmation can be refused alone', async () => {
    await handedOver();

    await run(context, 'ban', ['n', 'y', context.namespace], code('Anna'));
    assert.deepEqual(await context.banned(), { [uid('Ben')]: true });

    await context.client.seed('/banned', null);
    await run(context, 'ban', ['y', context.namespace, ''], code('Anna'));
    assert.deepEqual(await context.banned(), { [uid('Anna')]: true });

    await context.client.seed('/banned', null);
    const none = await run(context, 'ban', ['n', 'yes'], code('Anna'));
    assert.equal(none.asked.length, 2);
    assert.equal(await context.banned(), null);
    await assert.rejects(run(context, 'ban', ['y', 'demo-gradingscale'], code('Anna')), /Nothing was written/);
    assert.equal(await context.banned(), null);
  });

  test('a handed-over share: one walk takes all down and bans both uids', async () => {
    const id = await handedOver();
    const second = await context.listed('Anna');
    const neighbour = await context.listed('Other');

    const { asked, unused } = await run(context, 'reports', ['t', 'y', 'y', context.namespace, 'y'], undefined);

    assert.deepEqual(unused, []);
    assert.match(asked[1], /^Take down all 2 shares/);
    assert.match(asked[2], banQuestion(uid('Anna')));
    assert.match(asked[4], banQuestion(uid('Ben')));
    assert.deepEqual(await context.banned(), { [uid('Anna')]: true, [uid('Ben')]: true });
    await assertDown(id);
    await assertDown(second);
    assert.ok(await context.peek(`items/${neighbour}`));
  });

  test('declined bans still take everything down', async () => {
    const id = await handedOver();

    // Enter declines as `n` does.
    const { asked } = await run(context, 'reports', ['t', 'y', 'n', '', context.namespace]);

    assert.equal(asked.length, 5);
    await assertDown(id);
    assert.equal(await context.banned(), null);
  });

  test('without the y nothing is taken down and no ban is asked', async () => {
    await handedOver();
    const before = await context.everything();

    const { asked } = await run(context, 'reports', ['t', 'n']);

    assert.equal(asked.length, 2);
    assert.deepEqual(await context.everything(), before);
  });

  test('take down of one reported item offers its bans first', async () => {
    const id = await context.listed('Anna');
    assert.equal((await context.patch('Anna', await handOver(context.client, 'Anna', 'Ben', [id]))).status, 200);
    await report(context.client, 'Reader', id);
    const ownerAtBan = async () => {
      assert.equal(await context.peek(`owners/${id}`), uid('Ben'));
      return 'n';
    };

    const { asked, unused } = await run(context, 'reports', ['t', 'y', ownerAtBan, 'y', context.namespace]);

    assert.deepEqual(unused, []);
    assert.match(asked[3], banQuestion(uid('Ben')));
    assert.deepEqual(await context.banned(), { [uid('Ben')]: true });
    await assertDown(id);
  });

  test('a share published again while the person is looked at is not taken down', async () => {
    const id = await context.listed('Anna');
    await accuse('Reader', 'Anna', id);
    let replaced;
    const publishAgain = async () => {
      assert.equal((await context.stopSharing('Anna', id)).status, 200);
      await context.listed('Anna', { id, name: 'Something else' });
      replaced = await context.everything();
      return 'y';
    };

    const { said } = await run(context, 'reports', ['t', publishAgain, 'n', context.namespace]);

    assert.match(said, /Changed meanwhile/);
    assert.deepEqual(await context.everything(), replaced);
  });

  test('a code whose items are gone offers no take down, and ban still reaches the uid behind it', async () => {
    const id = await context.listed('Anna');
    await accuse('Reader', 'Anna', id);
    await context.stopSharing('Anna', id);

    const walk = await run(context, 'reports', ['t', 's']);
    assert.doesNotMatch(walk.asked[0], /ake all down/);
    assert.equal(walk.asked.length, 2);
    assert.match(walk.said, new RegExp(`"ban ${code('Anna')}"`));

    await run(context, 'ban', ['y', context.namespace], code('Anna'));
    assert.deepEqual(await context.banned(), { [uid('Anna')]: true });
  });

  test('a retired code has nobody to ban, and banned/retired is never written', async () => {
    const id = await context.listed('Deleted');
    await accuse('Reader', 'Deleted', id);
    await context.stopSharing('Deleted', id);
    await context.client.send('PUT', `/accountState/${uid('Deleted')}`, { token: context.client.token('Deleted'), body: { deleting: { '.sv': 'timestamp' } } });
    assert.equal((await context.patch('Deleted', retirement(uid('Deleted'), code('Deleted')))).status, 200);

    const { asked, said } = await run(context, 'ban', ['y', context.namespace], code('Deleted'));

    assert.deepEqual(asked, []);
    assert.match(said, /says "retired": nobody to ban there\.\nNobody to ban\./);
    assert.equal(await context.banned(), null);
  });

  test('a code nobody claimed has nobody to ban', async () => {
    const { asked, said } = await run(context, 'ban', [], code('Nobody'));

    assert.deepEqual(asked, []);
    assert.match(said, /No share carries this code now\.\n.*is empty: nobody to ban there\.\nNobody to ban\./);
  });

  test('owners with "retired", a slash or the hold prefix', async () => {
    const [retired, slash, held, heldRetired] = [
      await context.listed('Anna'), await context.listed('Anna'), await context.listed('Anna'), await context.listed('Anna'),
    ];
    await context.setOwner('Anna', retired, 'retired');
    await context.setOwner('Anna', slash, 'a/b\u001b');
    await context.setOwner('Anna', held, `!review!${uid('Ben')}`);
    await context.setOwner('Anna', heldRetired, '!review!retired');
    await context.seed(`publisherUids/${code('Anna')}`, 'retired');

    const { asked, said } = await run(context, 'ban', ['y', context.namespace], code('Anna'));

    assert.equal(asked.length, 2);
    assert.match(asked[0], banQuestion(uid('Ben')));
    assert.ok(said.includes(`owners/${retired} says "retired"`));
    assert.ok(said.includes(`owners/${heldRetired} says "retired"`));
    assert.ok(said.includes(`owners/${slash} holds "a/b\\u001b", which is no database key: skipped.`));
    assert.deepEqual(await context.banned(), { [uid('Ben')]: true });
    // `ban` releases no hold.
    assert.equal(await context.peek(`owners/${held}`), `!review!${uid('Ben')}`);
  });

  test('takedown prints the sharer code and the owner before its question', async () => {
    const id = await handedOver();
    const before = await context.everything();

    const { said, asked } = await run(context, 'takedown', ['n'], id);

    assert.ok(said.includes(`sharer code: ${code('Anna')}\nowner: "${uid('Ben')}"`));
    assert.equal(asked.length, 1);
    assert.deepEqual(await context.everything(), before);

    const gone = newShareId();
    await context.seed(`personReports/${gone}/x`, { by: code('Anna'), reason: 'other', at: 1 });
    assert.match((await run(context, 'takedown', ['n'], gone)).said, /sharer code: none\nowner: none/);
  });

  for (const [what, accused] of [['all of a code', true], ['one reported item', false]]) {
    test(`the end of the input at a ban question stops the run before it takes down ${what}`, async () => {
      const id = await handedOver();
      if (!accused) {
        await context.seed(`personReports/${id}`, null);
        await report(context.client, 'Reader', id);
      }
      const before = await context.everything();

      // The first ban is answered and the run confirmed; the input ends at the second ban question.
      await assert.rejects(run(context, 'reports', ['t', 'y', 'y', context.namespace]), /input ended/);

      assert.deepEqual(await context.banned(), { [uid('Anna')]: true });
      assert.deepEqual(await context.everything(), before);
    });
  }

  test('the end of the input at a ban question ends `ban`', async () => {
    await handedOver();

    await assert.rejects(run(context, 'ban', ['y', context.namespace], code('Anna')), /input ended/);

    assert.deepEqual(await context.banned(), { [uid('Anna')]: true });
  });

  /** The reported share has the id which sorts first. */
  async function reportedAndNot(role) {
    const [reported, other] = ['A'.repeat(22), 'B'.repeat(22)];
    await context.listed(role, { id: reported });
    await context.listed(role, { id: other });
    await accuse('Reader', role, reported);
    return [reported, other];
  }

  test('a take all down which is interrupted leaves the code listed: shares with a person report go last', async () => {
    const [reported, other] = await reportedAndNot('Anna');
    const answers = ['t', 'y', 'n', context.namespace];
    const ask = async () => answers.shift() ?? null;
    let shares = 0;
    // The run dies before the second takedown, after the line which names it.
    const say = (text) => {
      if (text.startsWith('"') && (shares += 1) === 2) throw new Error('interrupted');
    };

    await assert.rejects(commands.reports({ db: context.db, ask, say, confirm: confirmation(context.namespace, ask) }), /interrupted/);

    assert.equal(await context.peek(`items/${other}`), null);
    assert.ok(await context.peek(`items/${reported}`));
    assert.match((await run(context, 'list')).said, new RegExp(`person-reported  ${code('Anna')}`));
  });

  test('a share with a person report is kept when an earlier takedown was not done', async () => {
    const [reported, other] = await reportedAndNot('Anna');
    const publishAgain = async () => {
      assert.equal((await context.stopSharing('Anna', other)).status, 200);
      await context.listed('Anna', { id: other });
      return 'n';
    };

    const { said } = await run(context, 'reports', ['t', 'y', publishAgain, context.namespace]);

    assert.match(said, /Changed meanwhile/);
    assert.match(said, /Kept: its report keeps the code listed/);
    assert.ok(await context.peek(`items/${reported}`));
    assert.ok(await context.peek(`personReports/${reported}`));
  });

  test('a takedown keeps the reports about a person which name another code', async () => {
    const id = await context.listed('Anna');
    await accuse('Reader', 'Anna', id);
    assert.equal((await context.stopSharing('Anna', id)).status, 200);
    await context.listed('Ben', { id });
    await accuse('Reader2', 'Ben', id);

    const { said } = await run(context, 'takedown', ['y', context.namespace], id);

    assert.ok(said.includes(`reports about people name: ${[code('Anna'), code('Ben')].sort().join(' ')}`));
    assert.equal(await context.peek(`items/${id}`), null);
    assert.deepEqual(Object.keys(await context.peek(`personReports/${id}`)), [uid('Reader')]);
    assert.match((await run(context, 'list')).said, new RegExp(`^person-reported  ${code('Anna')}  reports: 1$`));
  });

  /** `swap` runs when the item is read whole, after the ids of the code were collected. */
  const swappedBeforeShown = (id, swap) => ({
    ...context,
    db: {
      ref: (path) => {
        const ref = context.db.ref(path);
        return path === `shared/v1/items/${id}` ? { get: async () => (await swap(), ref.get()) } : ref;
      },
    },
  });

  for (const [command, answers] of [['reports', ['s']], ['ban', ['n']]]) {
    test(`${command}: a share replaced by another code since the ids were collected is left out`, async () => {
      const [reported, other] = await reportedAndNot('Anna');
      const swapped = swappedBeforeShown(other, async () => {
        assert.equal((await context.stopSharing('Anna', other)).status, 200);
        await context.listed('Ben', { id: other });
      });

      const { said, asked } = await run(swapped, command, [...answers], command === 'ban' ? code('Anna') : undefined);

      assert.ok(said.includes(reported));
      assert.ok(!said.includes(other));
      assert.ok(!said.includes(uid('Ben')));
      assert.equal(asked.length, 1);
      assert.ok(!asked[0].includes(uid('Ben')) && !asked[0].includes(other));
      if (command === 'reports') assert.match(asked[0], /shares: 1\n/);
    });
  }

  test('a report says the item was replaced when the same code published under the id again', async () => {
    const id = await context.listed('Anna');
    await accuse('Reader', 'Anna', id);
    assert.equal((await context.stopSharing('Anna', id)).status, 200);
    await context.listed('Anna', { id });

    const { said } = await run(context, 'reports', ['s']);

    assert.match(said, new RegExp(`share ${id} \\(the item was replaced\\)`));
  });

  test('a report about an item past the cap stays after dismiss', async () => {
    const id = await context.listed('Anna');
    const createdAt = await context.createdAt(id);
    for (let user = 0; user < MAX_REPORTS + 1; user += 1) await context.seed(`reports/${id}/u${user}`, { reason: 'other', at: createdAt + user });

    await run(context, 'reports', ['d', context.namespace]);

    assert.deepEqual(Object.keys(await context.peek(`reports/${id}`)), ['u0']);
  });

  test('an item without a valid sharer code has nobody behind one', async () => {
    const id = await context.listed('Anna');
    await context.seed(`items/${id}/meta/by`, 'short');
    await context.seed('publisherUids/short', 'planted');
    await report(context.client, 'Reader', id);

    const { asked, said } = await run(context, 'reports', ['t', 'y', 'n', context.namespace]);

    assert.match(said, /No sharer code/);
    assert.deepEqual(asked.filter((prompt) => prompt.startsWith('Ban ')).length, 1);
    assert.match(asked[2], banQuestion(uid('Anna')));
  });

  /** Share A is reported and its sharer is reported from it, as the app's menu offers both; B is by the same sharer. */
  async function shareAndSharerReported() {
    const [a, b] = ['A'.repeat(22), 'B'.repeat(22)];
    await context.listed('Anna', { id: a });
    await context.listed('Anna', { id: b });
    await report(context.client, 'Reader', a);
    await accuse('Reader', 'Anna', a, 'offensive');
    return [a, b];
  }

  /** What the owner saw, in order: the lines and the questions. */
  async function transcript(command, answers, id) {
    const seen = [];
    const ask = async (prompt) => {
      seen.push(prompt);
      return answers.shift() ?? null;
    };
    const say = (text) => seen.push(text);
    await commands[command]({ db: context.db, ask, say, confirm: confirmation(context.namespace, ask) }, id);
    return seen.join('\n');
  }

  const before = (text, first, second) => {
    assert.ok(text.includes(first), first);
    assert.ok(text.includes(second), second);
    assert.ok(text.indexOf(first) < text.indexOf(second), `${first} before ${second}`);
  };

  const removes = () => `Other shares with code ${code('Anna')}: 1. "ban ${code('Anna')}" lists them.`;

  test('a reported share of a reported sharer: the person comes first, with the other share', async () => {
    const [a, b] = await shareAndSharerReported();
    const unchanged = await context.everything();

    const { asked } = await run(context, 'reports', ['s', 's']);
    const seen = await transcript('reports', ['s', 's']);

    assert.equal(asked.length, 2);
    assert.ok(asked[0].startsWith(`sharer code ${code('Anna')}, shares: 2\n[t]ake all down`), asked[0]);
    assert.ok(asked[1].includes(a) && asked[1].includes('[t]ake down'), asked[1]);
    before(seen, 'reports about the person: 1', '[t]ake all down');
    before(seen, `"Essay" (country "DE") ${b}`, '[t]ake all down');
    assert.deepEqual(await context.everything(), unchanged);
  });

  test('take all down at the person covers the reported share, which is not walked again', async () => {
    const [a, b] = await shareAndSharerReported();

    const { asked, unused } = await run(context, 'reports', ['t', 'y', 'n', context.namespace]);

    assert.deepEqual(unused, []);
    assert.equal(asked.length, 4);
    await assertDown(a);
    await assertDown(b);
  });

  test('after a skipped person, the takedown of the share first prints what it removes', async () => {
    const [a, b] = await shareAndSharerReported();

    const seen = await transcript('reports', ['s', 't', 'y', 'n', context.namespace]);

    before(seen, `"offensive"  share ${a}\nThe takedown of ${a} removes these.`, 'Take down "Essay"');
    before(seen, removes(), 'Take down "Essay"');
    await assertDown(a);
    assert.ok(await context.peek(`items/${b}`));
  });

  test('after a dismissed person there is nothing to print', async () => {
    const [a] = await shareAndSharerReported();

    const seen = await transcript('reports', ['d', context.namespace, 't', 'y', 'n']);

    assert.doesNotMatch(seen, /removes these/);
    await assertDown(a);
  });

  test('q at a person who was walked early ends the walk', async () => {
    await shareAndSharerReported();
    const unchanged = await context.everything();

    const { asked } = await run(context, 'reports', ['q']);

    assert.equal(asked.length, 1);
    assert.deepEqual(await context.everything(), unchanged);
  });

  test('review prints a person report before its reject removes it', async () => {
    const id = await context.waiting('Anna');
    await accuse('Reader', 'Anna', id);

    const seen = await transcript('review', ['r', 'n']);

    before(seen, `The takedown of ${id} removes these.`, 'Take down "Essay"');
  });

  test('takedown says how to find the other shares of the code, and prints the person report it removes', async () => {
    const [a] = await shareAndSharerReported();

    const seen = await transcript('takedown', ['n'], a);

    before(seen, `"ban ${code('Anna')}" lists the code's other shares.`, 'Take down "Essay"');
    before(seen, removes(), 'Take down "Essay"');
  });

  test('closed input stops a take all down before the next takedown', async () => {
    const [reported, other] = await reportedAndNot('Anna');
    const answers = ['t', 'y', 'n', context.namespace];
    const ask = async () => answers.shift() ?? null;
    let closed = false;
    // Ctrl-C while the first takedown runs: no question is open.
    const say = (text) => (closed ||= text === 'Done.');
    const session = { db: context.db, ask, say, confirm: confirmation(context.namespace, ask), inputEnded: () => closed };

    await assert.rejects(commands.reports(session), /input was closed/);

    assert.equal(await context.peek(`items/${other}`), null);
    assert.ok(await context.peek(`items/${reported}`));
  });

  test('a takedown which fails in a take all down sends to reports, not to list', async () => {
    await reportedAndNot('Anna');
    const failing = {
      ref: (path) => (path === 'shared/v1' ? { update: async () => Promise.reject(new Error('boom')) } : context.db.ref(path)),
    };

    const { said } = await run({ ...context, db: failing }, 'reports', ['t', 'y', 'n', context.namespace]);

    assert.match(said, /^Failed: "boom"\. Run "reports" again\.$/m);
    assert.doesNotMatch(said, /"list"/);
  });
});
