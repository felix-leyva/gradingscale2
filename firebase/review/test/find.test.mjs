import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { newShareId } from '../../test/support/sharing.mjs';
import { isSearchable } from '../find.mjs';
import { reviewGroup, run } from './support.mjs';

describe('find', () => {
  const context = reviewGroup('find');

  async function found(text) {
    const before = await context.everything();
    const { asked, said } = await run(context, 'find', [], text);
    assert.deepEqual(asked, []);
    assert.deepEqual(await context.everything(), before);
    const lines = said.split('\n');
    return { said, count: lines.at(-1), ids: lines.slice(0, -1).map((line) => line.slice(0, 22)).sort() };
  }

  test('by name, shared by, city and subject, and not by another field', async () => {
    await context.listed('Other', { name: 'Presentation', country: 'FR', meta: { sharedBy: 'B. Colleague' } });
    const id = await context.listed('Anna', { name: 'Essay 9b', city: 'Köln', meta: { sharedBy: 'A. Teacher', subject: 'History' } });

    for (const text of ['essay', 'Teacher', 'köln', 'History']) assert.deepEqual((await found(text)).ids, [id], text);
    for (const text of ['rubrics', 'Chemistry', 'Essay 9b A. Teacher']) assert.equal((await found(text)).said, 'Nothing found.', text);
    assert.match((await found('essay')).said, new RegExp(`^${id}  "rubrics" "DE" "Essay 9b"  city "Köln"  subject "History"  Shared by "A. Teacher"  \\d{4}-.*\nFound: 1\\.$`));
  });

  test('case, accents, spacing and invisible characters do not count, on both sides', async () => {
    await context.listed('Other', { name: 'Rubrik' });
    const id = await context.listed('Anna', { name: 'Redaccio\u0301n  de\u200b Straße' });

    for (const text of ['REDACCION DE', 'redacción de strasse', ' de\u00ad  straße ']) assert.deepEqual((await found(text)).ids, [id], text);
  });

  test('each share once, wherever it is', async () => {
    const indexed = await context.listed('A', { type: 'gradeScales' });
    const pending = await context.waiting('B');
    const unlisted = await context.waiting('C');
    await context.seed(`pending/${unlisted}`, null);
    const held = await context.listed('D');
    await context.seed(`owners/${held}`, '!review!someone');
    const unindexed = await context.listed('E');
    await context.seed(`index/rubrics/${unindexed}`, null);
    const ownerless = await context.listed('F');
    await context.seed(`owners/${ownerless}`, null);

    const { ids, count } = await found('Essay');

    assert.deepEqual(ids, [indexed, pending, unlisted, held, unindexed, ownerless].sort());
    assert.equal(count, 'Found: 6.');
  });

  test('more shares than one batch', async () => {
    for (let at = 0; at < 60; at += 1) {
      const id = newShareId();
      await context.seed(`owners/${id}`, 'someone');
      await context.seed(`items/${id}/meta`, { name: at % 30 === 29 ? 'Essay' : 'Distractor', country: 'DE' });
    }
    assert.equal((await found('Essay')).count, 'Found: 2.');
  });

  test('values which are no text are skipped, and a printed value is escaped', async () => {
    const broken = await context.listed('Other');
    await context.seed(`items/${broken}/meta`, { name: 5, sharedBy: { a: 'Essay' } });
    const gone = await context.listed('Other');
    await context.seed(`items/${gone}`, null);
    const id = await context.listed('Anna', { name: 'Essay\u001b[2J' });

    const { said, ids } = await found('Essay');

    assert.deepEqual(ids, [id]);
    assert.doesNotMatch(said, /\u001b/);
  });

  test('a text which would match everything is not searchable', () => {
    for (const text of ['', '  ', '\u200b', '\u0301', '\n']) assert.equal(isSearchable(text), false, JSON.stringify(text));
    assert.equal(isSearchable('a'), true);
  });
});
