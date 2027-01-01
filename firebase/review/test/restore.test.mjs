import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { batch, NOW, push, rowKey, rowPaths, upsert } from '../../test/support/sync.mjs';
import { digestOf } from '../restorePlan.mjs';
import { PAUSE_MS } from '../restoreSteps.mjs';
import { contentOf, fixture, Killed, NAMES, restoreGroup, withoutTimes } from './restoreSupport.mjs';

const { current, expected } = fixture();
const SWITCHES = [null, true, false];
/** Pause, eight parts of four rows, release, removal of the record. */
const PARTS = Math.ceil(Object.keys(expected.rows).length / 4);
const WRITES = PARTS + 3;
const die = () => {
  throw new Killed();
};
const killAfter = (write) => ({ after: (number) => number === write && die() });
const killBefore = (write) => ({ before: (number) => number === write && die() });

describe('restore', () => {
  const context = restoreGroup('run');
  const edit = (client, seq) => batch(client, 'A', [upsert(rowKey('students'))], seq);
  const status = async (body) => (await push(context.client, 'A', body)).status;

  const requireRestored = async (switchBefore) => {
    const { rows, meta } = await context.account();
    assert.deepEqual(contentOf(rows), contentOf(expected.rows));
    assert.deepEqual([meta.acks, meta.devices], [current.meta.acks, current.meta.devices]);
    assert.ok(meta.epoch >= expected.epoch);
    assert.ok(meta.lastWrite > current.meta.lastWrite);
    assert.equal(await context.pushEnabled(), switchBefore);
    assert.equal(await context.record(), null);
  };
  const requireNothingLeft = async (switchBefore = true) => {
    assert.equal(await context.account(), null);
    assert.equal(await context.pushEnabled(), switchBefore);
    assert.equal(await context.peek('/maintenance'), null);
  };

  test('writes the fixture, waits first, and touches nothing else', async () => {
    const other = await context.peek('/users/other');
    const { result, error, said, waits, writes } = await context.run();

    assert.equal(error, undefined);
    assert.equal(result, true);
    const { rows, meta } = await context.account();
    assert.deepEqual(withoutTimes(rows), withoutTimes(expected.rows));
    for (const row of Object.values(rows)) assert.ok(row.updatedAt > current.meta.lastWrite && (row.deletedAt ?? row.updatedAt) === row.updatedAt);
    assert.equal(meta.epoch, expected.epoch);
    await requireRestored(true);
    assert.equal(waits[0], PAUSE_MS);
    assert.equal(writes, WRITES);
    assert.deepEqual(await context.peek('/users/other'), other);
    assert.doesNotMatch(said, NAMES);
  });

  test('the ring comes with the end of the pause, and the epoch with the last rows', async () => {
    const seen = [];
    await context.run({}, { hooks: { after: (_, values) => seen.push(Object.keys(values).filter((path) => !path.includes('/rows/'))) } });

    const user = `users/${context.uid}`;
    assert.deepEqual(seen[0], ['config/sync/pushEnabled', 'maintenance/restore']);
    assert.ok(seen.slice(1, PARTS).every((paths) => paths.length === 0));
    assert.deepEqual(seen.slice(PARTS), [
      [`${user}/meta/epoch`, 'maintenance/restore/phase', 'maintenance/restore/digest'],
      ['config/sync/pushEnabled', `${user}/meta/lastWrite`, `maintenance/restored/${context.uid}`, 'maintenance/restore/phase'],
      ['maintenance/restore'],
    ]);
  });

  test('clients cannot write during the pause, and can before and after', async () => {
    assert.equal(await status(await edit(context.client)), 200);
    const old = await edit(context.client);
    const inPause = [];
    const { error } = await context.run({}, {
      wait: async (ms) => ms === PAUSE_MS && inPause.push(await status(await edit(context.client))),
      hooks: { after: async (number) => number <= PARTS + 1 && inPause.push(await status(await edit(context.client))) },
    });

    assert.equal(error, undefined);
    assert.equal(inPause.length, PARTS + 2);
    assert.ok(inPause.every((answer) => answer === 401));
    assert.equal(await status(old), 401, 'a batch frozen before the restore');
    assert.equal(await status(await edit(context.client)), 200);
  });

  test('a row sent before the pause and read only after it is part of the plan', async () => {
    const key = rowKey('students');
    const { error } = await context.run({}, { wait: (ms) => ms === PAUSE_MS && context.client.seed(`/users/${context.uid}/rows/${key}`, current.rows['students~p2']) });

    assert.equal(error, undefined);
    assert.ok((await context.account()).rows[key].deletedAt);
  });

  for (const switchBefore of SWITCHES) {
    test(`stopped at any write and run again, with pushEnabled ${switchBefore} before`, async () => {
      for (let write = 1; write <= WRITES; write += 1) {
        for (const hooks of [killBefore(write), killAfter(write)]) {
          await context.reset();
          await context.setSwitch(switchBefore);
          const stopped = await context.run({}, { hooks });
          assert.ok(stopped.error instanceof Killed, `write ${write}`);
          const begun = (await context.record()) !== null;
          if (begun && write <= PARTS + 1) assert.equal(await context.pushEnabled(), false);

          const { result, error, writes } = await context.run();

          if (begun || write === 1) {
            assert.equal(error, undefined, `write ${write}: ${error?.message}`);
            assert.equal(result, switchBefore !== false);
          } else {
            assert.match(error?.message ?? 'none', /already restored/);
            assert.equal(writes, 0);
          }
          await requireRestored(switchBefore);
        }
      }
    });
  }

  test('resume refuses while rows are missing, and --incomplete ends the pause after a question', async () => {
    for (const write of [1, 2, PARTS]) {
      await context.reset();
      await context.setSwitch(null);
      await context.run({}, { hooks: killAfter(write) });
      const before = await context.account();

      const refused = await context.resume({ incomplete: false });
      assert.match(refused.error.message, /not written everything/);
      const unconfirmed = await context.resume({ incomplete: true }, { answers: ['no'] });
      assert.match(unconfirmed.said, /PARTLY/);
      assert.equal(refused.writes + unconfirmed.writes, 0);
      assert.equal(await context.pushEnabled(), false);

      const { result, error } = await context.resume({ incomplete: true });
      assert.equal(error, undefined);
      assert.equal(result, true);
      assert.deepEqual(await context.account(), before);
      assert.equal(await context.pushEnabled(), null);
      assert.equal(await context.record(), null);
    }
  });

  test('resume finishes what is all written', async () => {
    for (const switchBefore of SWITCHES) {
      await context.reset();
      await context.setSwitch(switchBefore);
      await context.run({}, { hooks: killAfter(PARTS + 1) });
      const { rows } = await context.account();

      const { result, error } = await context.resume({ incomplete: false });

      assert.equal(error, undefined);
      assert.equal(result, switchBefore !== false);
      await requireRestored(switchBefore);
      assert.deepEqual((await context.account()).rows, rows);
    }
  });

  test('run writes no row and no epoch again when all is written', async () => {
    await context.run({}, { hooks: killAfter(PARTS + 1) });
    const { rows, meta } = await context.account();

    assert.equal((await context.run({ minEpoch: 90 })).error, undefined);

    const after = await context.account();
    assert.deepEqual([after.rows, after.meta.epoch], [rows, meta.epoch]);
  });

  test('without a record resume writes nothing, also if writes are off', async () => {
    for (const switchBefore of SWITCHES) {
      await context.setSwitch(switchBefore);
      const { result, writes, error } = await context.resume({ incomplete: true });

      assert.equal(error, undefined);
      assert.equal(writes, 0);
      assert.equal(result, switchBefore !== false);
      assert.equal(await context.pushEnabled(), switchBefore);
    }
  });

  const grade = 'criterionGrades~e1~p2~c1';
  /** A teacher's change after the release. Returns the account with it. */
  const gradeAgain = async () => {
    const { rev } = (await context.account()).rows[grade];
    assert.equal(await status(await batch(context.client, 'A', [rowPaths(grade, { rev: rev + 1, updatedAt: NOW, by: 'd1', 'v/levelKey': 'l2' })])), 200);
    return context.account();
  };
  const note = () => context.peek(`/maintenance/restored/${context.uid}`);

  test('stopped at any write after the last rows, the steps of RESTORE.md never undo what a teacher wrote since', async () => {
    for (let write = PARTS + 1; write <= WRITES; write += 1) {
      await context.reset();
      await context.run({}, { hooks: killAfter(write) });
      const inUse = write > PARTS + 1;
      const { rows, meta } = inUse ? await gradeAgain() : await context.account();

      const { result, error } = await context.resume({ incomplete: false });
      assert.equal(error, undefined);
      assert.equal(result, true);
      const again = await context.run();

      assert.match(again.error?.message ?? 'none', /already restored/);
      assert.equal(again.writes, 0);
      const after = await context.account();
      assert.deepEqual([after.rows, after.meta.epoch], [rows, meta.epoch], `write ${write}`);
      if (inUse) assert.equal(after.rows[grade].v.levelKey, 'l2');
      assert.equal(await context.record(), null);
    }
  });

  test('given up, run again to the end and stopped: the next run is refused and changes nothing', async () => {
    await context.run({}, { hooks: killAfter(3) });
    await context.resume({ incomplete: true });
    assert.equal(await note(), null);
    const stopped = await context.run({}, { hooks: killAfter(WRITES) });
    assert.ok(stopped.error instanceof Killed);
    await gradeAgain();
    const before = await context.peek('/');

    const resumed = await context.resume({ incomplete: false });
    assert.match(resumed.said, /no unfinished run.*same file.*--min-epoch.*refuses/s);
    for (const minEpoch of [undefined, 90]) {
      const { error, writes, waits } = await context.run({ minEpoch });
      assert.match(error?.message ?? 'none', /already restored.* on \d{4}-\d\d-\d\dT.*--again/);
      assert.equal(writes + waits.length, 0);
    }

    assert.deepEqual(await context.peek('/'), before);
  });

  test('--again restores a second time after a warning, and can be stopped and gone on with', async () => {
    await context.run();
    const first = await gradeAgain();
    const { error, said } = await context.run({ again: true }, { hooks: killAfter(3) });
    assert.ok(error instanceof Killed);
    assert.match(said, /WARNING: .*entered since/);

    assert.equal((await context.run()).error, undefined);

    const { rows, meta } = await context.account();
    assert.equal(first.rows[grade].v.levelKey, 'l2');
    assert.deepEqual(contentOf(rows), contentOf(expected.rows));
    assert.deepEqual(meta.acks, first.meta.acks);
    assert.equal(await context.pushEnabled(), true);
    assert.equal(await context.record(), null);
    assert.equal(meta.epoch, first.meta.epoch + 1);
    assert.equal((await note()).epoch, meta.epoch);
  });

  test('a second restore that was given up can be run without --again', async () => {
    await context.run();
    await context.run({ again: true }, { hooks: killAfter(3) });
    await context.resume({ incomplete: true });
    assert.equal(await note(), null);

    assert.equal((await context.run()).error, undefined);
    await requireRestored(true);
  });

  test('another backup file is not refused', async () => {
    await context.run();
    const later = context.fileWith('later.json', JSON.stringify({ users: { [context.uid]: fixture().backup } }));

    assert.equal((await context.run({ file: later })).error, undefined);
    assert.match((await context.run({ file: later })).error.message, /already restored/);
  });

  test('a run that begins and ends while the person thinks is not followed by a second one', async () => {
    for (const again of [false, true]) {
      await context.reset();
      const meanwhile = async () => ((await context.run()), context.uid);
      const { error, writes } = await context.run({ again }, { answers: [context.namespace, meanwhile] });

      assert.match(error?.message ?? 'none', /Another run/);
      assert.equal(writes, 0);
    }
  });

  test('after the release nothing but the record goes: what teachers wrote since stays', async () => {
    for (const command of [() => context.run({ minEpoch: 90 }), () => context.resume({ incomplete: false }), () => context.resume({ incomplete: true })]) {
      await context.reset();
      await context.run({}, { hooks: killAfter(PARTS + 2) });
      assert.equal((await context.record()).phase, 'released');
      assert.equal(await status(await edit(context.client)), 200);
      const before = await context.account();

      const { result, said, writes } = await command();

      assert.equal(result, true);
      assert.match(said, /already finished/);
      assert.equal(writes, 1);
      assert.deepEqual(await context.account(), before);
      assert.equal(await context.record(), null);
    }
  });

  test('after the release a switch set to false by hand stays', async () => {
    for (const command of [() => context.run(), () => context.resume({ incomplete: false })]) {
      await context.reset();
      await context.run({}, { hooks: killAfter(PARTS + 2) });
      await context.setSwitch(false);

      const { result } = await command();

      assert.equal(result, false);
      assert.equal(await context.pushEnabled(), false);
      assert.equal(await context.record(), null);
    }
  });

  test('a given up run is not called finished', async () => {
    await context.run({}, { hooks: killAfter(2) });
    await context.resume({ incomplete: true }, { hooks: killAfter(1) });

    const { said } = await context.run();

    assert.match(said, /without a complete restore/);
    assert.equal((await context.run()).error, undefined);
    await requireRestored(true);
  });

  test('if the second plan fails, only the call that made the pause ends it', async () => {
    const damage = (ms) => ms === PAUSE_MS && context.client.seed(`/users/${context.uid}/rows/students~p2/rev`, 'x');

    const first = await context.run({}, { wait: damage });
    assert.match(first.error.message, /on the server/);
    assert.equal(await context.pushEnabled(), true);
    assert.equal(await context.record(), null);

    await context.reset();
    await context.run({}, { hooks: killAfter(3) });
    const record = await context.record();
    const again = await context.run({}, { wait: damage });
    assert.match(again.error.message, /on the server/);
    assert.equal(await context.pushEnabled(), false);
    assert.deepEqual(await context.record(), record);
  });

  test('a later run keeps the lowest epoch of the first', async () => {
    for (const minEpoch of [undefined, 20]) {
      await context.reset();
      await context.run({ minEpoch: 40 }, { hooks: killAfter(2) });
      await context.run({ minEpoch });

      assert.equal((await context.account()).meta.epoch, 40);
    }
  });

  test('what does not match in the end keeps the pause', async () => {
    const spoil = { after: (number) => number === PARTS + 1 && context.client.seed(`/users/${context.uid}/rows/students~p2/v/name`, 'Other') };
    const { error } = await context.run({}, { hooks: spoil });

    assert.match(error.message, /not what was written/);
    assert.equal(await context.pushEnabled(), false);
    assert.equal((await context.record()).phase, 'written');
    assert.match((await context.resume({ incomplete: false })).error.message, /not what was written/);
    assert.equal((await context.resume({ incomplete: true })).result, true);
    assert.equal(await context.pushEnabled(), true);
    await context.run();
    await requireRestored(true);
  });

  test('an account deleted during the run stays deleted', async () => {
    // From the pause to the release: before each write that follows, and after it.
    for (let write = 1; write <= PARTS + 2; write += 1) {
      for (const moment of write === 1 ? ['after'] : ['before', 'after']) {
        await context.reset();
        const { error } = await context.run({}, { hooks: { [moment]: (number) => number === write && context.deleteAccount() } });

        assert.match(error?.message ?? 'none', /has deleted this account/, `${moment} write ${write}`);
        await requireNothingLeft();
      }
    }
  });

  test('also if the script is killed right after the part, by the next run or resume', async () => {
    for (let write = 2; write <= PARTS + 2; write += 1) {
      for (const next of [() => context.run(), () => context.resume({ incomplete: false }), () => context.resume({ incomplete: true })]) {
        await context.reset();
        await context.run({}, { hooks: { before: (number) => number === write && context.deleteAccount(), after: (number) => number === write && die() } });
        assert.notEqual(await context.account(), null, 'the part brought rows back');

        const { error, said } = await next();

        assert.match(error.message, /has deleted this account/);
        assert.doesNotMatch(said, NAMES);
        await requireNothingLeft();
      }
    }
  });

  test('a deletion found after the release leaves the switch to the owner', async () => {
    await context.run({}, { hooks: killAfter(PARTS + 2) });
    await context.setSwitch(false);
    await context.deleteAccount();

    await context.resume({ incomplete: false });

    await requireNothingLeft(false);
  });

  test('a deletion which is not ours is refused and not touched', async () => {
    await context.markDeleted();
    const before = await context.peek('/');

    for (const answers of [undefined, []]) {
      const { error, writes } = await context.run({}, { ...(answers ? { answers } : {}) });
      assert.match(error.message, /deleting this account/);
      assert.equal(writes, 0);
    }
    assert.deepEqual(await context.peek('/'), before);
  });

  test('what changes while the person thinks is asked again', async () => {
    const deleted = await context.run({}, { answers: [context.namespace, async () => (await context.markDeleted(), context.uid)] });
    assert.match(deleted.error.message, /deleting this account/);

    await context.reset();
    const taken = await context.run({}, { answers: [context.namespace, async () => (await context.run({}, { hooks: killAfter(1) }), context.uid)] });
    assert.match(taken.error.message, /Another run/);

    const finished = await context.run({}, { answers: [context.namespace, async () => (await context.run(), context.uid)] });
    assert.match(finished.error.message, /Another run/);
    assert.equal(deleted.writes + taken.writes + finished.writes, 0);

    await context.reset();
    const off = await context.run({}, { answers: [context.namespace, async () => (await context.setSwitch(false), context.uid)] });
    assert.equal(off.result, false);
    assert.equal(await context.pushEnabled(), false);
  });

  test('resume writes nothing if another run has worked while the person thinks', async () => {
    for (const [write, incomplete] of [[PARTS + 1, false], [2, true]]) {
      await context.reset();
      await context.run({}, { hooks: killAfter(write) });
      let before;
      const finishedMeanwhile = async () => {
        assert.equal((await context.run()).error, undefined);
        before = await context.peek('/');
        return context.namespace;
      };

      const { error, writes } = await context.resume({ incomplete }, { answers: [finishedMeanwhile] });

      assert.match(error?.message ?? 'none', /Another run/);
      assert.equal(writes, 0);
      assert.deepEqual(await context.peek('/'), before);
    }
  });

  test('refusals write nothing', async () => {
    const { file, uid, namespace } = context;
    const otherFile = context.fileWith('other.json', JSON.stringify({ users: { [uid]: fixture().backup, other: fixture().backup } }));
    for (const [arrange, options, answers, reason] of [
      [null, { uid: 'nobody' }, undefined, /no account with this uid/],
      [null, { uid: 'other' }, undefined, /no living rows/],
      [null, {}, ['wrong', uid], /Nothing was written/],
      [null, {}, [namespace, 'other'], /Nothing was written/],
      [null, {}, [namespace], /Nothing was written/],
      [() => context.setSwitch('off'), {}, undefined, /neither true nor false/],
      [() => context.client.seed('/config/sync/minWriteSchema', 2), {}, undefined, /before a migration/],
      [() => context.client.seed('/maintenance/restore', { uid }), {}, undefined, /damaged/],
      [() => context.run({}, { hooks: killAfter(2) }), { file: otherFile }, undefined, /another account or another file/],
      [() => context.run({}, { hooks: killAfter(2) }), { file: otherFile, uid: 'other' }, [namespace, 'other'], /another account or another file/],
    ]) {
      await context.reset();
      await arrange?.();
      const before = await context.peek('/');
      const { error, writes, said } = await context.run({ file, uid, ...options }, answers ? { answers } : {});

      assert.match(error?.message ?? 'none', reason);
      assert.equal(writes, 0);
      assert.deepEqual(await context.peek('/'), before);
      assert.doesNotMatch(said, NAMES);
    }
  });

  test('check shows the plan and writes nothing', async () => {
    const before = await context.peek('/');
    const { result, writes, said, waits } = await context.call('check', { file: context.file, uid: context.uid }, { answers: [], maxRows: undefined });

    assert.equal(result, true);
    assert.equal(writes + waits.length, 0);
    assert.deepEqual(await context.peek('/'), before);
    assert.match(said, /students: 3 now, 2 in the backup, 1 will be deleted\n/);
    assert.match(said, /criterionGrades: 6 now, 5 in the backup, 4 will be deleted, 2 of the backup without/);
    assert.match(said, /Epoch: 2 now, 1 in the backup, 3 after/);
    assert.match(said, /pushEnabled: true/);
    assert.match(said, /Unfinished run: none/);
    assert.match(said, /Last complete restore: none/);
    assert.doesNotMatch(said, /WARNING/);
    assert.doesNotMatch(said, NAMES);
  });

  test('check tells of an unfinished run, a deletion and an emptied account', async () => {
    await context.run({}, { hooks: killAfter(2) });
    await context.markDeleted();
    await context.client.seed(`/users/${context.uid}/meta`, null);

    const { said } = await context.call('check', { file: context.file, uid: context.uid });

    assert.match(said, /Unfinished run: uid "a-restore", phase writing, writes before: true/);
    assert.match(said, /YES, the account cannot be restored/);
    assert.match(said, /WARNING: .*--min-epoch/);
  });

  test('check tells of a complete restore, and whether it was of the same file', async () => {
    await context.run();
    const later = context.fileWith('later.json', JSON.stringify({ users: { [context.uid]: fixture().backup } }));
    const said = async (file) => (await context.call('check', { file, uid: context.uid })).said;

    assert.match(await said(context.file), /Last complete restore: \d{4}-.*epoch 3, THIS backup file.*refuses/);
    assert.match(await said(later), /Last complete restore: \d{4}-.*epoch 3, another backup file\n/);
  });

  test('an emptied account comes back above the epoch that the owner names', async () => {
    await context.client.seed(`/users/${context.uid}`, null);

    assert.equal((await context.run({ minEpoch: 50 })).error, undefined);

    const { rows, meta } = await context.account();
    assert.equal(meta.epoch, 50);
    assert.equal(digestOf(rows, 50).length, 64);
    assert.ok(rows['students~p2'].rev === 8 && rows['students~p3'] === undefined);
  });

  describe('the accepted terms for students\' data', () => {
    const accepted = { v: 1, at: 7 };
    const backup = (terms) => {
      const { rows, meta } = fixture().backup;
      return context.fileWith('terms.json', JSON.stringify({ users: { [context.uid]: { rows, meta: { ...meta, ...(terms ? { terms } : {}) } } } }));
    };
    const terms = async () => (await context.account()).meta.terms;

    test('come back as they were, in the commit with the epoch', async () => {
      const writes = [];
      const { error } = await context.run({ file: backup(accepted) }, { hooks: { after: (_, values) => writes.push(Object.keys(values)) } });

      assert.equal(error, undefined);
      assert.deepEqual(await terms(), accepted);
      const user = `users/${context.uid}/meta`;
      const withTerms = writes.filter((paths) => paths.includes(`${user}/terms`));
      assert.equal(withTerms.length, 1);
      assert.ok(withTerms[0].includes(`${user}/epoch`));
    });

    test('are never replaced, also not when the teacher accepts during the run', async () => {
      const newer = { v: 2, at: 9 };
      const accept = () => context.client.seed(`/users/${context.uid}/meta/terms`, newer);
      await accept();
      assert.equal((await context.run({ file: backup(accepted) })).error, undefined);
      assert.deepEqual(await terms(), newer);

      await context.reset();
      const hooks = { after: (number) => number === PARTS && accept() };
      assert.equal((await context.run({ file: backup(accepted) }, { hooks })).error, undefined);
      assert.deepEqual(await terms(), newer);
    });

    test('are not made up', async () => {
      assert.equal((await context.run({ file: backup() })).error, undefined);
      assert.equal(await terms(), undefined);
    });
  });

  /** Rubrics of 3 and 6 MB, each a part of its own. */
  const bigBackup = (count) => {
    const { rows, meta } = fixture().backup;
    const big = Array.from({ length: count }, (_, i) => [`rubrics~big${i}`, { ...rows['rubrics~r1'], v: { id: `big${i}`, body: (i % 2 ? '€' : '\u0001').repeat(1_000_000), sortKey: 1 } }]);
    return { rows: { ...rows, ...Object.fromEntries(big) }, meta };
  };
  const bigFile = (count) => context.fileWith('big.json', JSON.stringify({ users: { [context.uid]: bigBackup(count) } }));

  test('big parts arrive whole and are paced', async () => {
    const { error, waits } = await context.run({ file: bigFile(6) }, { maxRows: undefined });

    assert.equal(error, undefined);
    assert.equal((await context.account()).rows['rubrics~big1'].v.body, bigBackup(6).rows['rubrics~big1'].v.body);
    // 27 MB at 32 MB a minute; nothing waits for the last part.
    assert.ok(waits.slice(1).reduce((sum, ms) => sum + ms, 0) > 30_000);
  });

  test('a deletion between two parts is seen before the next one, and before the wait for it', async () => {
    const file = bigFile(3);
    // A part of small rows is followed by a wait of milliseconds, but only where the database was that fast.
    const isNoticeable = (ms) => ms !== PAUSE_MS && ms > 1_000;
    let pauses = 0;
    const inWait = await context.run({ file }, { maxRows: undefined, wait: (ms) => isNoticeable(ms) && (pauses += 1) === 1 && context.deleteAccount() });
    assert.match(inWait.error.message, /has deleted this account/);
    // Before a big row comes a part of small ones, which is not followed by a noticeable wait.
    const partsBefore = inWait.writes - 3;
    await requireNothingLeft();

    await context.reset();
    const afterPart = await context.run({ file }, { maxRows: undefined, hooks: { after: (number) => number === partsBefore + 1 && context.deleteAccount() } });
    assert.match(afterPart.error.message, /has deleted this account/);
    assert.equal(afterPart.writes, inWait.writes);
    assert.equal(afterPart.waits.filter(isNoticeable).length, inWait.waits.filter(isNoticeable).length - 1);
    await requireNothingLeft();
  });
});
