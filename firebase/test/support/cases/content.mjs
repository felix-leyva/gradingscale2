// What a row holds in `v` (architecture 5.1 and 6.4), and that the rows of the app's encoder pass.
import { goldenRows, sent } from '../golden.mjs';
import { rowCase } from '../row-case.mjs';
import { acceptance, refusal } from '../runner.mjs';
import { NOW, batch, contents, push, pushed, rowKey, rowPaths, tombstone, upsert, userPath } from '../sync.mjs';

const TEXT = 1000;
const BODY = 1_000_000;

const v = (field, value) => ({ extra: { [`v/${field}`]: value } });

const write = async (client, rows) => push(client, 'A', await batch(client, 'A', rows));

/** Revives a tombstone and says nothing about its content. */
const envelopeOnly = (key) => rowPaths(key, { rev: 3, updatedAt: NOW, deletedAt: null });

const withoutSortKey = ({ sortKey, ...others }) => others;

const wrongType = (value) => (typeof value === 'string' ? 5 : `${value}`);

const fieldFaults = (collection) =>
  Object.entries(contents[collection]).flatMap(([field, value]) => [
    [`no ${field}`, collection, v(field, undefined)],
    [`${field} of another type`, collection, v(field, wrongType(value))],
    [`${field} as an object`, collection, v(field, { a: 1 })],
  ]);

/** One collection per text field is enough: a field has the same rule in all of them. */
const textFields = Object.fromEntries(
  Object.entries(contents).flatMap(([collection, fields]) =>
    Object.keys(fields)
      .filter((field) => typeof fields[field] === 'string' && field !== 'body')
      .map((field) => [field, collection]),
  ),
);

const texts = (length) => Object.entries(textFields).map(([field, collection]) => [`${field} of ${length}`, collection, v(field, 'x'.repeat(length))]);

const goldenCase = {
  group: 'content',
  name: 'the golden rows of the app are accepted',
  real: null,
  arrange: async () => {
    const living = goldenRows.filter(({ row }) => row.deletedAt === undefined);
    const deleted = goldenRows.filter(({ row }) => row.deletedAt !== undefined);
    const found = [...new Set(living.map(({ row }) => row.c))].sort();
    const known = Object.keys(contents).sort();
    if (found.join() !== known.join()) throw new Error(`Golden rows of ${found}, but the rules tests know ${known}`);
    if (deleted.length === 0) throw new Error('No golden tombstone');
    return { living, deleted };
  },
  refused: async (client, { living }) => {
    const damaged = living.map((golden) => (golden.row.c === 'criterionGrades' ? { ...golden, row: { ...golden.row, v: { ...golden.row.v, exactPercent: 81 } } } : golden));
    return [refusal('one wrong value among them', await write(client, damaged.map((golden) => sent(golden))))];
  },
  control: async (client, { living, deleted }) => [
    acceptance('all living rows in one batch', await write(client, living.map((golden) => sent(golden)))),
    acceptance('the tombstones', await write(client, deleted.map((golden) => sent(golden, { rev: 2 })))),
  ],
};

export const content = [
  goldenCase,
  ...Object.keys(contents).map((collection) =>
    rowCase('content', `every field of ${collection} is required and typed`, fieldFaults(collection), [['complete', collection, {}]]),
  ),
  rowCase(
    'content',
    'optional and empty values are accepted',
    [['an exactPercent as text', 'criterionGrades', v('exactPercent', '0.5')]],
    [
      ['no exactPercent', 'criterionGrades', v('exactPercent', null)],
      ['an exactPercent', 'criterionGrades', v('exactPercent', 0.5)],
      ['an empty name', 'students', v('name', '')],
    ],
  ),
  rowCase(
    'content',
    'numbers stay in range',
    [
      ...[['grades', 'percentage'], ['criterionGrades', 'exactPercent']].flatMap(([collection, field]) =>
        [1.0001, -0.0001].map((value) => [`${field} ${value}`, collection, v(field, value)]),
      ),
      ...[0, -1].map((value) => [`totalPoints ${value}`, 'gradeScales', v('totalPoints', value)]),
      ['position 1.5', 'rosterRows', v('position', 1.5)],
      ['sortKey 1.5', 'students', v('sortKey', 1.5)],
    ],
    [
      ...[['grades', 'percentage'], ['criterionGrades', 'exactPercent']].flatMap(([collection, field]) =>
        [0, 1].map((value) => [`${field} ${value}`, collection, v(field, value)]),
      ),
      ['totalPoints 0.5', 'gradeScales', v('totalPoints', 0.5)],
      ...[-1, 0].map((value) => [`position ${value}`, 'rosterRows', v('position', value)]),
      // The app writes the time in milliseconds, or the old `rowid`; its decoder takes any whole number.
      ...[-1, 0, 1782400000000].map((value) => [`sortKey ${value}`, 'students', v('sortKey', value)]),
    ],
  ),
  rowCase(
    'content',
    'texts have a limit',
    [
      ...texts(TEXT + 1),
      [`body of ${BODY + 1}`, 'rubrics', v('body', 'x'.repeat(BODY + 1))],
      ['a body in a student', 'students', v('body', 'x')],
    ],
    [...texts(TEXT), [`body of ${BODY}`, 'rubrics', v('body', 'x'.repeat(BODY))]],
  ),
  rowCase(
    'content',
    'a scale and a rubric name the share they come from, or none',
    ['gradeScales', 'rubrics'].flatMap((collection) =>
      [['a number', 5], ['a boolean', true], ['an object', { a: 1 }], [`a text of ${TEXT + 1}`, 'x'.repeat(TEXT + 1)]].map(
        ([what, value]) => [`${what} as sourceShareId`, collection, v('sourceShareId', value)],
      ),
    ),
    ['gradeScales', 'rubrics'].flatMap((collection) => [
      ['no sourceShareId', collection, {}],
      ['sourceShareId null', collection, v('sourceShareId', null)],
      ['a share id', collection, v('sourceShareId', 'Az09-_Az09-_Az09-_Az09')],
      [`a sourceShareId of ${TEXT}`, collection, v('sourceShareId', 'x'.repeat(TEXT))],
    ]),
  ),
  rowCase(
    'content',
    'a newer app may add small fields',
    [
      [`an unknown text of ${TEXT + 1}`, 'students', v('later', 'x'.repeat(TEXT + 1))],
      ['an unknown object', 'students', v('later', { a: 1 })],
    ],
    [
      ['a number', 'students', v('later', 1782500000000)],
      ['a text of 22', 'gradeScales', v('later', 'x'.repeat(22))],
      [`a text of ${TEXT}`, 'students', v('later', 'x'.repeat(TEXT))],
      ['a boolean', 'classes', v('later', true)],
      ['null', 'gradeScales', v('later', null)],
    ],
  ),
  {
    group: 'content',
    name: 'a tombstone holds no content, except of a class or a rubric',
    real: null,
    arrange: async (client) => {
      const keys = { student: rowKey('students'), named: rowKey('classes'), unnamed: rowKey('classes'), rubric: rowKey('rubrics'), withoutText: rowKey('rubrics') };
      await pushed(client, 'A', Object.values(keys).map((key) => upsert(key)));
      return keys;
    },
    refused: async (client, { student, named, rubric }) => [
      refusal('a student with its content', await write(client, [tombstone(student, { extra: { v: contents.students } })])),
      refusal('deletedAt by path, so that the name stays', await write(client, [rowPaths(student, { rev: 2, updatedAt: NOW, deletedAt: NOW })])),
      refusal('a class with half of its content', await write(client, [tombstone(named, { extra: { v: { name: '9b' } } })])),
      refusal('a class with its content but no sortKey', await write(client, [tombstone(named, { extra: { v: withoutSortKey(contents.classes) } })])),
      ...(await Promise.all(
        Object.entries({
          'half of its content': { id: 'x' },
          'its content but no sortKey': withoutSortKey(contents.rubrics),
          [`a body of ${BODY + 1}`]: { ...contents.rubrics, body: 'x'.repeat(BODY + 1) },
          'a number as body': { ...contents.rubrics, body: 5 },
          'the content of a class': contents.classes,
        }).map(async ([what, content]) => refusal(`a rubric with ${what}`, await write(client, [tombstone(rubric, { extra: { v: content } })]))),
      )),
    ],
    control: async (client, { student, named, unnamed, rubric, withoutText }) => [
      acceptance('a student without content', await write(client, [tombstone(student)])),
      acceptance('a class with its content', await write(client, [tombstone(named, { extra: { v: contents.classes } })])),
      acceptance('a class without', await write(client, [tombstone(unnamed)]), {
        holds: (await client.peek(`${userPath(client, 'A')}/rows/${named}/v/name`)) === contents.classes.name,
      }),
      acceptance('a rubric with its content', await write(client, [tombstone(rubric, { extra: { v: { ...contents.rubrics, body: 'x'.repeat(BODY) } } })])),
      acceptance('a rubric without', await write(client, [tombstone(withoutText)]), {
        holds: (await client.peek(`${userPath(client, 'A')}/rows/${rubric}/v/body`))?.length === BODY,
      }),
    ],
  },
  {
    group: 'content',
    name: 'a row that lives has content',
    real: null,
    arrange: async (client) => {
      const [kept, dropped, student, rubric] = [rowKey('classes'), rowKey('classes'), rowKey('students'), rowKey('rubrics')];
      await pushed(client, 'A', [kept, dropped, student, rubric].map((key) => upsert(key)));
      await pushed(client, 'A', [tombstone(kept, { extra: { v: contents.classes } }), tombstone(dropped), tombstone(student), tombstone(rubric)]);
      return { kept, dropped, student, rubric };
    },
    refused: async (client, { dropped, student, rubric }) => [
      refusal('a class revived without content', await write(client, [envelopeOnly(dropped)])),
      refusal('a student revived without content', await write(client, [envelopeOnly(student)])),
      refusal('a rubric revived without content', await write(client, [envelopeOnly(rubric)])),
    ],
    control: async (client, { kept, dropped, student, rubric }) => [
      acceptance('a class whose tombstone kept it', await write(client, [envelopeOnly(kept)])),
      acceptance('a class revived with content', await write(client, [upsert(dropped, { rev: 3 })])),
      acceptance('a student revived with content', await write(client, [upsert(student, { rev: 3 })])),
      acceptance('a rubric revived with content', await write(client, [upsert(rubric, { rev: 3 })])),
    ],
  },
];
