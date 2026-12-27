import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { newShareId } from '../../test/support/sharing.mjs';
import { itemText, printable, reportsText, summary } from '../show.mjs';
import { reviewGroup, run } from './support.mjs';

// ESC, CR, newline, BEL, DEL, C1 CSI, bidi override, zero width, line and paragraph separator.
const HOSTILE = '\u001b[31m\r\n\u0007\u007f\u009b\u202e\u200b\u2028\u2029';
const FORBIDDEN = /[\u0000-\u0009\u000b-\u001f\u007f-\u009f\p{Cf}\p{Zl}\p{Zp}]/u;
const ID = 'A'.repeat(22);

const item = (text) => ({ type: text, meta: { country: text, name: text, [text]: text }, payload: JSON.stringify({ [text]: [text] }), v: text, createdAt: text, listed: text });

describe('show', () => {
  const context = reviewGroup('show');

  test('no control or format character of the database reaches the terminal', () => {
    for (const text of [
      itemText(ID, item(HOSTILE)),
      itemText(HOSTILE, { ...item(HOSTILE), payload: `not JSON ${HOSTILE}` }),
      summary(HOSTILE, item(HOSTILE)),
      reportsText([{ reason: HOSTILE, at: HOSTILE }]),
      printable(HOSTILE),
    ]) {
      assert.doesNotMatch(text, FORBIDDEN);
      assert.match(text, /\\u\{202e\}/);
    }
  });

  test('a newline inside a value does not start a line', () => {
    const lines = itemText(ID, item('Essay\napproved: yes')).split('\n');

    assert.ok(!lines.some((line) => line.startsWith('approved')));
  });

  test('umlauts and emoji stay as they are; a joined emoji shows its joiner', () => {
    assert.equal(printable('Prüfung 🎓'), '"Prüfung 🎓"');
    assert.equal(printable('👩‍🏫'), '"👩\\u{200d}🏫"');
  });

  test('a payload that is not JSON is shown escaped', () => {
    assert.ok(itemText(ID, { ...item('x'), payload: '{broken\u001b' }).endsWith('"{broken\\u001b"'));
  });

  test('a payload is indented up to 32 levels and printed raw beyond', () => {
    const nested = (levels) => `${'['.repeat(levels)}1${']'.repeat(levels)}`;
    const shown = (levels) => itemText(ID, { ...item('x'), payload: nested(levels) });

    assert.ok(shown(32).includes('\n  [\n'));
    assert.ok(shown(33).endsWith(`"${nested(33)}"`));
  });

  test('an over-nested payload and a very long one are printed raw, and the walk goes on', async () => {
    const deep = `${'['.repeat(100_000)}${']'.repeat(100_000)}`;
    const long = JSON.stringify({ text: 'x'.repeat(199_989) });
    assert.equal(long.length, 200_000);
    const wide = JSON.stringify(Array(40_000).fill([0]));
    const ids = [];
    for (const [role, payload] of [['A', deep], ['B', long], ['C', wide], ['D', '{"last":true}']]) ids.push(await context.waiting(role, { payload }));

    const { said, asked } = await run(context, 'review', ['s', 's', 's', 's']);

    assert.equal(asked.length, 4);
    assert.ok(said.includes(`"${deep}"`));
    assert.ok(said.includes('x'.repeat(199_989)));
    assert.ok(said.includes(JSON.stringify(wide)));
    assert.match(said, /\{\n  "last": true\n\}/);
  });

  test('an item that cannot be approved is reported escaped, the walk goes on and reject works', async () => {
    const id = newShareId();
    await context.seed(`items/${id}`, { type: `odd\u001b`, meta: { country: 'DE', name: 'Odd' }, payload: '{}', v: 1, createdAt: 1, listed: false });
    await context.seed(`pending/${id}`, { type: 'odd', country: 'DE', name: 'Odd', createdAt: 1 });
    await context.seed(`owners/${id}`, 'someone');
    const next = await context.waiting('Anna');

    const failed = await run(context, 'review', ['a', context.namespace, 'a']);

    assert.match(failed.said, /Failed: "Unknown type: odd\\u001b"/);
    assert.equal(await context.peek(`owners/${id}`), 'someone');
    assert.equal(await context.peek(`items/${next}/listed`), true);

    await run(context, 'review', ['r', 'y', context.namespace]);
    assert.equal(await context.peek(`items/${id}`), null);
  });

  test('list prints no control or format character of a name, country, type or id', async () => {
    // A key cannot hold the ASCII controls or brackets; these pass the database.
    const id = 'id\u009b\u202e\u200b\u2028\u2029';
    const fields = { type: 'rubrics', meta: { country: 'DE', name: 'x' }, payload: '{}', v: 1, createdAt: 1, listed: false };
    await context.seed(`items/${id}`, fields);
    await context.seed(`pending/${id}`, { type: 'rubrics', country: 'DE', name: 'x', createdAt: 1 });
    const each = [{ ...fields, type: HOSTILE }, { ...fields, meta: { country: HOSTILE, name: 'x' } }, { ...fields, meta: { country: 'DE', name: HOSTILE } }];
    for (const [index, hostile] of each.entries()) {
      await context.seed(`items/${String(index).repeat(22)}`, hostile);
      await context.seed(`pending/${String(index).repeat(22)}`, { type: 'rubrics', country: 'DE', name: 'x', createdAt: 2 });
    }

    const { said } = await run(context, 'list');

    assert.equal(said.split('\n').length, 4);
    assert.doesNotMatch(said, FORBIDDEN);
    assert.match(said, /pending  "id\\u\{9b\}\\u\{202e\}/);
  });

  test('a payload with a repeated key is shown as written, so nothing in it goes unread', () => {
    const shown = (payload) => itemText(ID, { ...item('x'), payload });

    for (const payload of ['{"name":"Unread","name":"ok"}', '{"a":[{"b":"Unread","b":1}]}', '{"a":"Unread","\\u0061":2}']) {
      assert.match(shown(payload), /a key is repeated, shown as written:/, payload);
      assert.ok(shown(payload).includes('Unread'), payload);
    }
    // Control: colons, quotes and backslashes inside texts are not keys, and the same key in two objects is fine.
    const fine = JSON.stringify({ 'a:b': 'c: "d": \\', list: [{ name: ':' }, { name: ':' }], empty: {}, ['__proto__x']: null });
    assert.doesNotMatch(shown(fine), /repeated/);
    assert.ok(shown(fine).includes('\n  "a:b"'));
  });
});
