import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { mkdtempSync, rmSync, symlinkSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, describe, test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { gzipSync } from 'node:zlib';
import { goldenRows } from '../../test/support/golden.mjs';
import { readBackup } from '../restoreFile.mjs';
import { digestOf, MAX_PART_BYTES, MAX_ROWS, mayKnowHigherEpoch, nextEpoch, partsOf, planOf } from '../restorePlan.mjs';
import { gradableCriteria, isAlive, parentsOf, rowProblem } from '../restoreRows.mjs';
import { Stop } from '../review.mjs';
import { fixture } from './restoreSupport.mjs';

const uid = 'demo-uid';
const student = (rev = 1, changes = {}) => ({ c: 'students', s: 1, rev, updatedAt: 1, by: 'd1', v: { id: 'x', name: 'Ada Example', sortKey: 1 }, ...changes });
const gone = (rev = 1, changes = {}) => ({ c: 'students', s: 1, rev, updatedAt: 1, by: 'd1', deletedAt: 1, ...changes });
const rubric = (body) => ({ c: 'rubrics', s: 1, rev: 1, updatedAt: 1, by: 'd1', v: { id: 'x', body, sortKey: 1 } });
const account = (rows, meta = {}) => ({ rows, meta });
const plan = (backup, current, more = {}) => planOf({ uid, backup: account(backup), current: account(current), ...more });
const planned = (backup, current) => Object.fromEntries(plan({ 'students~living': student(), ...backup }, current).rows);
const rowsOfPart = (part) => Object.entries(part.values).map(([path, row]) => [path.split('/').at(-1), row]);

describe('plan of a restore', () => {
  const folder = mkdtempSync(join(tmpdir(), 'restore-plan-'));
  after(() => rmSync(folder, { recursive: true, force: true }));

  test('the fixture: the same rows in the same order', () => {
    const { backup, current, expected } = fixture();

    const { rows, epoch } = planOf({ uid, backup, current });

    assert.deepEqual(rows.map(([key]) => key), Object.keys(expected.rows));
    assert.deepEqual(Object.fromEntries(rows), expected.rows);
    assert.equal(epoch, expected.epoch);
  });

  test('every revision is above both sides', () => {
    for (const [then, now, rev] of [[7, 2, 8], [3, 3, 4], [2, 7, 8]]) {
      assert.equal(planned({ 'students~a': student(then) }, { 'students~a': student(now) })['students~a'].rev, rev);
    }
    assert.equal(planned({ 'students~a': student(4) }, {})['students~a'].rev, 5);
    assert.equal(planned({}, { 'students~a': student(4) })['students~a'].rev, 5);
  });

  test('a tombstone on either side', () => {
    const rows = planned(
      { 'students~deletedThen': gone(2), 'students~deletedNow': student(1), 'students~both': gone(2) },
      { 'students~deletedThen': student(3), 'students~deletedNow': gone(2), 'students~both': gone(2), 'students~new': student(1) },
    );

    assert.deepEqual(Object.keys(rows).filter((key) => isAlive(rows[key])).sort(), ['students~deletedNow', 'students~living']);
    assert.deepEqual(rows['students~new'], { c: 'students', s: 1, rev: 2, updatedAt: { '.sv': 'timestamp' }, deletedAt: { '.sv': 'timestamp' }, by: 'restore' });
  });

  test('the tombstone of a class or a rubric keeps its content, and every row its schema', () => {
    for (const [c, v] of [['classes', { id: 'k', name: '9b', archived: false, sortKey: 1 }], ['rubrics', rubric('{}').v]]) {
      const kept = { c, s: 2, rev: 1, updatedAt: 1, by: 'd1' };
      const then = { [`${c}~a`]: { ...kept, deletedAt: 1, v }, [`${c}~bare`]: { ...kept, deletedAt: 1 }, 'students~a': student(1, { s: 3 }) };
      const rows = planned(then, { [`${c}~b`]: { ...kept, v }, 'students~a': student(5, { s: 1 }) });

      for (const id of ['a', 'b']) assert.deepEqual([rows[`${c}~${id}`].v, rows[`${c}~${id}`].s, isAlive(rows[`${c}~${id}`])], [v, 2, false], `${c}~${id}`);
      assert.deepEqual([Object.hasOwn(rows[`${c}~bare`], 'v'), isAlive(rows[`${c}~bare`])], [false, false], c);
      assert.equal(rows['students~a'].s, 3);
    }
  });

  /** The fixture's evaluation e1 of the rubric r1 and the class k1; `changes` damage the backup. */
  const restoredWith = (changes) => {
    const { backup, current } = fixture();
    changes(backup.rows);
    return Object.fromEntries(planOf({ uid, backup, current }).rows);
  };
  const deleteRow = (rows, key, { keepsContent = true } = {}) => {
    const { v, ...envelope } = rows[key];
    rows[key] = { ...envelope, deletedAt: 5, ...(keepsContent ? { v } : {}) };
  };
  const { expected: { rows: untouched } } = fixture();

  test('a deleted rubric or class that a living evaluation names counts as alive, with all below it', () => {
    for (const gone of [['rubrics~r1'], ['classes~k1'], ['rubrics~r1', 'classes~k1']]) {
      assert.deepEqual(restoredWith((rows) => gone.forEach((key) => deleteRow(rows, key))), untouched, gone.join());
    }
  });

  test('without content it stays deleted, and all below it goes', () => {
    for (const [gone, other] of [['rubrics~r1', 'classes~k1'], ['classes~k1', 'rubrics~r1']]) {
      const rows = restoredWith((backup) => {
        deleteRow(backup, gone, { keepsContent: false });
        deleteRow(backup, other);
      });

      const dead = Object.keys(untouched).filter((key) => /^(evaluations|rosterRows|criterionGrades)~e1(~|$)/.test(key) || key === gone);
      assert.ok(dead.some((key) => isAlive(untouched[key]) && key.startsWith('criterionGrades')));
      for (const key of dead) assert.equal(isAlive(rows[key]), false, `${key} without ${gone}`);
      assert.equal(isAlive(rows[other]), false, `${other}: its only evaluation cannot come back`);
    }
  });

  test('a deleted rubric stays deleted without a living evaluation', () => {
    const rows = restoredWith((backup) => {
      backup['rubrics~unused'] = { ...backup['rubrics~r1'], deletedAt: 5 };
      deleteRow(backup, 'evaluations~e1', { keepsContent: false });
      deleteRow(backup, 'rubrics~r1');
    });

    for (const key of ['rubrics~unused', 'rubrics~r1', 'evaluations~e1']) assert.equal(isAlive(rows[key]), false, key);
    assert.ok(rows['rubrics~r1'].v);
  });

  test('after every part the account is complete in itself', () => {
    const { backup, current } = fixture();
    const { parts } = planOf({ uid, backup, current, maxRows: 1 });
    const seen = structuredClone(current.rows);
    const isLost = (row) => !gradableCriteria(seen[seen[row.p2].p1]).has(row.v.criterionId);
    let rubricWritten = false;

    assert.equal(parts.length, Object.keys(fixture().expected.rows).length);
    for (const part of parts) {
      for (const [key, row] of rowsOfPart(part)) {
        seen[key] = row;
        rubricWritten ||= row.c === 'rubrics';
      }
      const living = Object.entries(seen).filter(([, row]) => isAlive(row));
      for (const [key, row] of living) assert.ok(parentsOf(row).every((parent) => isAlive(seen[parent])), key);
      if (rubricWritten) assert.deepEqual(living.filter(([, row]) => row.c === 'criterionGrades' && isLost(row)), []);
    }
  });

  test('counts say what happens to each collection', () => {
    const { counts } = planOf({ uid, ...fixture() });
    const of = (name) => counts.find(({ collection }) => collection === name);

    assert.deepEqual(of('students'), { collection: 'students', now: 3, backup: 2, deleted: 1, orphans: 0 });
    assert.deepEqual(of('rosterRows'), { collection: 'rosterRows', now: 3, backup: 3, deleted: 1, orphans: 1 });
    assert.deepEqual(of('criterionGrades'), { collection: 'criterionGrades', now: 6, backup: 5, deleted: 4, orphans: 2 });
  });

  test('a criterion with parts cannot be graded, and of an unreadable rubric nothing is lost', () => {
    const body = JSON.stringify({ criteria: [{ id: 'a', subCriteria: [] }, { id: 'b', subCriteria: [{ id: 'b1' }] }, { id: 'c' }] });
    assert.deepEqual([...gradableCriteria(rubric(body))], ['a', 'b1', 'c']);

    const { backup, current } = fixture();
    backup.rows['rubrics~r1'].v.body = 'not json';
    const rows = Object.fromEntries(planOf({ uid, backup, current }).rows);
    assert.ok(isAlive(rows['criterionGrades~e1~p2~c9']));
  });

  test('parts of at most 500 rows', () => {
    const rows = (count) => Object.fromEntries(Array.from({ length: count }, (_, i) => [`students~s${i}`, student()]));

    assert.deepEqual(plan(rows(MAX_ROWS), {}).parts.map(({ count }) => count), [500]);
    assert.deepEqual(plan(rows(MAX_ROWS + 1), {}).parts.map(({ count }) => count), [500, 1]);
  });

  test('parts of at most 4 MB of UTF-8, a bigger row alone', () => {
    const sized = (id, bytes) => {
      const [{ bytes: empty }] = partsOf([[id, rubric('')]], uid);
      return [id, rubric('x'.repeat(bytes - empty))];
    };
    const partSizes = (...sizes) => partsOf(sizes.map((bytes, i) => sized(`rubrics~r${i}`, bytes)), uid).map(({ count }) => count);
    const half = MAX_PART_BYTES / 2;

    assert.deepEqual(partSizes(half, half - 1), [2]);
    assert.deepEqual(partSizes(half, half), [2]);
    assert.deepEqual(partSizes(half, half + 1), [1, 1]);
    assert.deepEqual(partSizes(1000, MAX_PART_BYTES + 1, 1000), [1, 1, 1]);
  });

  test('forty of the largest rubrics fit, whatever their characters are', () => {
    for (const [character, bytes] of [['x', 1], ['€', 3], ['\u0001', 6]]) {
      const rows = Object.fromEntries(Array.from({ length: 40 }, (_, i) => [`rubrics~r${i}`, rubric(character.repeat(1_000_000))]));
      const { parts } = plan(rows, {});

      assert.equal(parts.reduce((sum, { count }) => sum + count, 0), 40);
      for (const part of parts) {
        assert.equal(part.count === 1 || part.bytes <= MAX_PART_BYTES, true);
        assert.ok(part.bytes >= part.count * bytes * 1_000_000 && Buffer.byteLength(JSON.stringify(part.values)) <= part.bytes + 1);
      }
    }
  });

  test('what cannot be written is refused, without a name', () => {
    const roster = { c: 'rosterRows', s: 1, rev: 1, updatedAt: 1, by: 'd1', p1: 'evaluations~a', p2: 'students~b', v: { evaluationId: 'a', studentId: 'b', position: 0, leftClass: false } };
    const v = student().v;
    assert.equal(rowProblem('rosterRows~a~b', roster), null);
    for (const [what, key, row] of [
      ['key', 'Ada Example', student()], ['key', 'students~', student()], ['key', 'students~a~b', student()], ['key', `students~${'x'.repeat(600)}`, student()],
      ['collection', 'classes~a', student()], ['row', 'students~a', 'Ada Example'], ['revision', 'students~a', student(0)], ['revision', 'students~a', student(1.5)],
      ['schema', 'students~a', student(1, { s: undefined })], ['deletion time', 'students~a', gone(1, { deletedAt: 'yes' })],
      ['no content', 'students~a', student(1, { v: undefined })], ['missing field', 'students~a', student(1, { v: { id: 'x', name: 'Ada Example' } })],
      ['nested', 'students~a', student(1, { v: { ...v, extra: {} } })], ['null', 'students~a', student(1, { v: { ...v, name: null } })],
      ['endless', 'students~a', student(1, { v: { ...v, sortKey: Infinity } })], ['half a character', 'students~a', student(1, { v: { ...v, name: '\ud800' } })],
      ['field name', 'students~a', student(1, { v: { ...v, 'a/b': 1 } })],
      ['parent missing', 'rosterRows~a~b', { ...roster, p2: undefined }], ['wrong parent', 'rosterRows~a~b', { ...roster, p2: 'classes~b' }],
      ['content of a deleted rubric', 'rubrics~a', { ...rubric({ name: 'Ada' }), deletedAt: 1 }], ['half of it', 'rubrics~a', { ...rubric('{}'), v: { id: 'x', body: 'Ada' }, deletedAt: 1 }],
      ['a number as its body', 'rubrics~a', { ...rubric(5), deletedAt: 1 }],
      ['size', 'rubrics~a', rubric('\u0001'.repeat(2_000_000))],
    ]) {
      assert.throws(() => plan({ 'students~living': student(), [key]: row }, {}), (error) => error instanceof Stop && !/Ada/.test(error.message), what);
    }
    assert.throws(() => plan({ 'students~a': student() }, { 'students~b': student('x') }), /on the server/);
  });

  test('a backup without living rows, or from before a migration, is refused', () => {
    assert.throws(() => plan({}, { 'students~a': student() }), /no living rows/);
    assert.throws(() => plan({ 'students~a': gone() }, {}), /no living rows/);
    assert.throws(() => plan({ 'students~a': student() }, {}, { minWriteSchema: 2 }), /before a migration/);
    assert.equal(plan({ 'students~a': student() }, {}, { minWriteSchema: 1 }).rows.length, 1);
  });

  test('every golden row of the app can be restored', () => {
    for (const { file, key, row } of goldenRows) assert.equal(rowProblem(key, row), null, file);
  });

  test('the epoch is above all that a device can be shown to know', () => {
    const acks = (...epochs) => Object.fromEntries(epochs.map((epoch, i) => [`d${i}`, { epoch }]));

    assert.equal(nextEpoch({ epoch: 4 }, { epoch: 2 }), 5);
    assert.equal(nextEpoch({ epoch: 1 }, { epoch: 6 }), 7);
    assert.equal(nextEpoch({ acks: acks(1, 3) }, { epoch: 2 }), 4);
    assert.equal(nextEpoch({ epoch: 1 }, { epoch: 1, acks: acks(8, 2) }), 9);
    assert.equal(nextEpoch({}, {}), 1);
    assert.equal(nextEpoch({ epoch: 4 }, {}, 3), 5);
    assert.equal(nextEpoch({ epoch: 4 }, {}, 50), 50);
  });

  test('an account that was emptied or begun again is noticed', () => {
    const acks = { d1: {}, d2: {} };
    assert.equal(mayKnowHigherEpoch({ epoch: 1, acks }, { epoch: 1, acks }), false);
    assert.equal(mayKnowHigherEpoch({ epoch: 1, acks }, { epoch: 1, acks: { d1: {} } }), false);
    assert.equal(mayKnowHigherEpoch({ epoch: 1, acks: { d1: {} } }, { epoch: 1, acks }), true);
    assert.equal(mayKnowHigherEpoch({ acks }, { epoch: 1, acks }), true);
    assert.equal(mayKnowHigherEpoch({ epoch: 1, acks }, { epoch: 2, acks }), true);
  });

  test('the digest sees every change but the time', () => {
    const digest = digestOf({ 'students~a': student(), 'students~b': gone() }, 1);
    assert.equal(digestOf({ 'students~b': gone(1, { deletedAt: 9 }), 'students~a': student(1, { updatedAt: 9 }) }, 1), digest);
    for (const [rows, epoch] of [
      [{ 'students~a': student(), 'students~b': gone() }, 2], [{ 'students~a': student() }, 1],
      [{ 'students~a': student(2), 'students~b': gone() }, 1], [{ 'students~a': student(), 'students~b': gone(1, { deletedAt: undefined }) }, 1],
    ]) assert.notEqual(digestOf(rows, epoch), digest);
  });

  test('a backup is read as JSON or gzipped, and anything else is refused without quoting it', () => {
    const file = (content) => {
      const path = join(folder, 'backup');
      writeFileSync(path, content);
      return path;
    };
    const text = JSON.stringify({ users: { [uid]: { rows: { 'students~a': student() } } } });

    assert.deepEqual(readBackup(file(text), uid).account, { rows: { 'students~a': student() }, meta: {} });
    assert.deepEqual(readBackup(file(gzipSync(text)), uid).account.rows, { 'students~a': student() });
    assert.equal(readBackup(file(text), uid, text.length).account.meta.epoch, undefined);
    assert.equal(readBackup(file(gzipSync(text)), uid).hash, readBackup(file(text), uid).hash);
    assert.notEqual(readBackup(file(text), uid).hash, readBackup(file(`${text} `), uid).hash);
    for (const [content, reason] of [
      ['Ada Example', /cannot be read as JSON/], ['[]', /no \/users/], ['{"users":[]}', /no \/users/], [`{"users":{"${uid}":true}}`, /no account/],
      ['{"users":{"other":{}}}', /no account/], [`{"users":{"${uid}":{"rows":"Ada Example"}}}`, /malformed/],
      [Buffer.from([0x22, 0xff, 0x22]), /not UTF-8/], [Buffer.from([0x1f, 0x8b, 1, 2]), /damaged gzip/],
    ]) assert.throws(() => readBackup(file(content), uid), (error) => error instanceof Stop && reason.test(error.message) && !/Ada/.test(error.message));
    for (const content of [text, gzipSync(text), gzipSync(text.repeat(9))]) assert.throws(() => readBackup(file(content), uid, text.length - 1), /longest text Node/);
    assert.throws(() => readBackup(join(folder, 'missing'), uid), /ENOENT/);
  });

  test('a backup inside the repository is refused, also behind a link, and git ignores its usual names', () => {
    const review = fileURLToPath(new URL('..', import.meta.url));
    const link = join(folder, 'link.json');
    symlinkSync(join(review, 'package.json'), link);

    for (const path of [join(review, 'package.json'), join(review, '../../README.md'), link]) {
      assert.throws(() => readBackup(path, uid), (error) => error instanceof Stop && /inside the repository/.test(error.message), path);
    }
    const names = ['demo-default-rtdb-export.json', '2026-12-28_export_1.json', '2026-12-28_demo_data.json', '2026-12-28_demo_data.json.gz'];
    const ignored = execFileSync('git', ['check-ignore', ...names], { cwd: review, encoding: 'utf8' });
    assert.deepEqual(ignored.trim().split('\n'), names);
  });
});
