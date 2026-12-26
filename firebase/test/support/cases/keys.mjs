// Key encoding (architecture 6.2) and the batch limit (6.5).
import { acceptance, refusal } from '../runner.mjs';
import { batch, family, newId, push, rowKey, tombstone, upsert, userPath } from '../sync.mjs';

const write = async (client, rows) => push(client, 'A', await batch(client, 'A', rows));

const many = (count) => {
  const prefix = newId('bulk');
  return Array.from({ length: count }, (_, i) => `students~${prefix}-${i}`);
};

/** Every part of a key in turn: empty, lower case hex, and an escape of no and of one digit. */
const badlyEncoded = ([collection, ...others]) =>
  ['', 'a!2f', 'a!', 'a!2'].flatMap((bad) =>
    [...others, bad].map((_, position) => [collection, ...others.slice(0, position), bad, ...others.slice(position)].join('~')),
  );

export const keys = [
  {
    group: 'keys',
    name: 'encoded keys are accepted and numeric keys come back as an array',
    real: 'adapted',
    arrange: async (client) => {
      const [classId, studentId] = [`${newId('a')}!2F!7E!21`, '!'];
      const [parentClass, student] = [rowKey('classes', classId), rowKey('students', studentId)];
      const listed = rowKey('classes');
      // No client can store a list in `v` any more, so the numeric keys are seeded.
      await client.seed(`${userPath(client, 'A')}/rows/${listed}/v/list`, { 0: 'a', 1: 'b', 2: 'c' });
      return { key: rowKey('classMembers', classId, studentId), parents: [parentClass, student], listed };
    },
    refused: async (client) => [
      refusal('an unencoded dot', await write(client, [upsert(`classes~${newId('a')}.1`)]), { expected: 400 }),
    ],
    control: async (client, { key, parents, listed }) => {
      const response = await write(client, [...parents.map((parent) => upsert(parent)), upsert(key, { parents })]);
      const list = await client.send('GET', `${userPath(client, 'A')}/rows/${listed}/v/list`, { token: client.token('A') });
      return [
        acceptance('~ and ! in the key', response),
        acceptance('numeric keys as array', list, { holds: Array.isArray(list.body) }),
      ];
    },
  },
  {
    group: 'keys',
    name: 'a key has a known collection and the right number of encoded parts',
    real: null,
    // Tombstones: they need neither content nor parents, so only the key can be wrong.
    refused: async (client) => {
      const wrong = [
        'foo~1', 'Students~a', 'students', 'students~', 'students~a~b', 'xstudents~a',
        'classMembers~a', 'classMembers~a~b~c', 'rosterRows~a', 'criterionGrades~a~b', 'criterionGrades~a~b~c~d',
        'students~!!', 'students~a b', 'students~ä',
        ...[['students'], ['classMembers', 'b'], ['criterionGrades', 'b', 'c']].flatMap(badlyEncoded),
      ];
      const results = [];
      for (const key of wrong) results.push(refusal(key, await write(client, [tombstone(key, { rev: 1 })])));
      return results;
    },
    control: async (client) => {
      const right = [
        ...['gradeScales', 'grades', 'rubrics', 'classes', 'students', 'evaluations'].map((collection) => `${collection}~Az_-09`),
        'classMembers~a~b', 'rosterRows~a~b', 'criterionGrades~a~b~c', 'students~!', 'students~!2F', 'students~a!2Fb!7E',
        'classMembers~!~a!2F', 'classMembers~a~!', 'criterionGrades~!~!~!',
      ];
      const results = [];
      for (const key of right) results.push(acceptance(key, await write(client, [tombstone(key, { rev: 1 })])));
      return results;
    },
  },
  {
    group: 'keys',
    name: 'the key begins with the collection of the row',
    real: null,
    arrange: async () => ({ member: 'classMembers~a~b' }),
    refused: async (client, { member }) => {
      const results = [];
      for (const [what, c] of [['another collection', 'rosterRows'], ['a longer beginning of the key', 'classMembers~a'], ['a number', 1], ['a part of the name', 'class']]) {
        results.push(refusal(what, await write(client, [tombstone(member, { rev: 1, extra: { c } })])));
      }
      return results;
    },
    control: async (client, { member }) => [acceptance('its own', await write(client, [tombstone(member, { rev: 1 })]))],
  },
  {
    group: 'keys',
    name: '500 rows go in one batch',
    real: 'adapted',
    arrange: async () => ({ rows: many(500) }),
    refused: async (client, { rows }) => {
      const bad = rows.map((key, i) => upsert(key, { rev: i === 499 ? 2 : 1 }));
      const response = await write(client, bad);
      const intact = (await client.peek(`${userPath(client, 'A')}/rows/${rows[0]}`)) === null;
      return [refusal('one of 500 rows wrong', response, { intact })];
    },
    control: async (client, { rows }) => {
      const response = await write(client, rows.map((key) => upsert(key)));
      const holds = (await client.peek(`${userPath(client, 'A')}/rows/${rows[499]}`)) !== null;
      return [acceptance('500 rows', response, { holds })];
    },
  },
  {
    group: 'keys',
    name: '499 rows go in one batch, most of them grades with three parents',
    real: null,
    arrange: async () => {
      const { keys, parents, rows } = family();
      const start = keys.criterionGrades.slice(0, keys.criterionGrades.lastIndexOf('~'));
      const grades = Array.from({ length: 490 }, (_, i) => `${start}~c${i}`);
      const build = (last = {}) => [...rows(), ...grades.map((key, i) => upsert(key, { parents: parents.criterionGrades, ...(i === 489 ? last : {}) }))];
      return { build, last: grades[489] };
    },
    refused: async (client, { build }) => {
      const response = await write(client, build({ extra: { 'v/exactPercent': 2 } }));
      return [refusal('one wrong value', response, { intact: (await client.peek(`${userPath(client, 'A')}/rows`)) === null })];
    },
    control: async (client, { build, last }) => {
      const response = await write(client, build());
      return [acceptance('499 rows', response, { holds: (await client.peek(`${userPath(client, 'A')}/rows/${last}`)) !== null })];
    },
  },
];
