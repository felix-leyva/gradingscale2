import { rowCase } from '../row-case.mjs';
import { acceptance, refusal } from '../runner.mjs';
import { NOW, batch, family, push, pushed, rowKey, rowPaths, tombstone, upsert, userPath } from '../sync.mjs';

const write = async (client, rows) => push(client, 'A', await batch(client, 'A', rows));

const idOf = (key) => key.slice(key.indexOf('~') + 1);

const childCollections = Object.keys(family().parents);

/** The longest key the server takes. */
const KEY = 768;

export const parents = [
  rowCase(
    'parents',
    'a child names all its parents, each of the right collection',
    childCollections.flatMap((collection) => [
      ...family().parents[collection].map((_, i) => [`no p${i + 1}`, collection, { extra: { [`p${i + 1}`]: undefined } }]),
      ['no parents at all', collection, { parents: [] }],
    ]),
    childCollections.map((collection) => ['all of them', collection, {}]),
  ),
  {
    group: 'parents',
    name: 'the parents fit the collection and the key',
    real: null,
    arrange: async (client) => {
      const [own, other] = [family(), family()];
      await pushed(client, 'A', [...own.rows(), ...other.rows()]);
      return { own: own.keys, other: other.keys };
    },
    refused: async (client, { own, other }) => {
      const similar = `criterionGrades~${idOf(own.evaluations)}~${idOf(own.students)}2~c`;
      const attempts = [
        ['a grade in a class', rowKey('grades'), [own.classes]],
        ['an evaluation in two classes', rowKey('evaluations'), [own.classes, own.classes]],
        ['an evaluation of two rubrics', rowKey('evaluations'), [own.rubrics, own.rubrics]],
        ['an evaluation with swapped parents', rowKey('evaluations'), [own.classes, own.rubrics]],
        ...['classMembers', 'rosterRows'].flatMap((collection) => {
          const first = collection === 'classMembers' ? 'classes' : 'evaluations';
          return [
            [`${collection} of another student`, own[collection], [own[first], other.students]],
            [`${collection} of another ${first}`, own[collection], [other[first], own.students]],
            [`${collection} with swapped parents`, own[collection], [own.students, own[first]]],
          ];
        }),
        ['a criterion grade of another student', own.criterionGrades, [own.rosterRows, own.evaluations, other.students]],
        ['a criterion grade of another evaluation', own.criterionGrades, [own.rosterRows, other.evaluations, own.students]],
        ['a criterion grade in another roster row', own.criterionGrades, [other.rosterRows, own.evaluations, own.students]],
        ['a criterion grade under the key of another student', own.criterionGrades, [other.rosterRows, other.evaluations, other.students]],
        ['a criterion grade under the key of a student whose id only begins the same', similar, [own.rosterRows, own.evaluations, own.students]],
        ['a criterion grade with swapped parents', own.criterionGrades, [own.rosterRows, own.students, own.evaluations]],
      ];
      const results = [];
      for (const [fault, key, parents] of attempts) {
        const rev = Object.values(own).includes(key) ? 2 : 1;
        results.push(refusal(fault, await write(client, [upsert(key, { rev, parents })])));
      }
      return results;
    },
    control: async (client, { own }) => [
      acceptance('a grade in its scale', await write(client, [upsert(rowKey('grades'), { parents: [own.gradeScales] })])),
      acceptance('an evaluation', await write(client, [upsert(rowKey('evaluations'), { parents: [own.rubrics, own.classes] })])),
      acceptance('a class member', await write(client, [upsert(own.classMembers, { rev: 2, parents: [own.classes, own.students] })])),
      acceptance('a roster row', await write(client, [upsert(own.rosterRows, { rev: 2, parents: [own.evaluations, own.students] })])),
      acceptance('a criterion grade', await write(client, [upsert(own.criterionGrades, { rev: 2, parents: [own.rosterRows, own.evaluations, own.students] })])),
    ],
  },
  {
    group: 'parents',
    name: 'every parent has to live, in any position',
    real: null,
    arrange: async (client) => {
      // One family per position, because a parent is tied to the key of its child.
      const families = [family(), family(), family()];
      const missing = [family(), family(), family()];
      await pushed(client, 'A', families.flatMap(({ rows }) => rows()));
      await pushed(client, 'A', families.map(({ parents }, i) => tombstone(parents.criterionGrades[i])));
      return { families, missing };
    },
    refused: async (client, { families, missing }) => {
      const results = [];
      for (const position of [0, 1, 2]) {
        const deleted = families[position];
        results.push(refusal(`deleted p${position + 1}`, await write(client, [
          upsert(deleted.keys.criterionGrades, { rev: 2, parents: deleted.parents.criterionGrades }),
        ])));
        const { keys, parents } = missing[position];
        const others = parents.criterionGrades.filter((_, i) => i !== position);
        // The other parents are seeded: a roster row cannot be pushed without its own parents.
        for (const key of others) await client.seed(`${userPath(client, 'A')}/rows/${key}`, { c: key.split('~')[0], s: 1, rev: 1 });
        results.push(refusal(`missing p${position + 1}`, await write(client, [upsert(keys.criterionGrades, { parents: parents.criterionGrades })])));
      }
      return results;
    },
    control: async (client, { families, missing }) => {
      const [{ keys, parents }] = missing;
      await client.seed(`${userPath(client, 'A')}/rows/${keys.rosterRows}`, { c: 'rosterRows', s: 1, rev: 1 });
      const revived = families[2];
      return [
        acceptance('all three exist', await write(client, [upsert(keys.criterionGrades, { parents: parents.criterionGrades })])),
        acceptance('the parent revived with its child', await write(client, [
          upsert(revived.keys.students, { rev: 3 }),
          upsert(revived.keys.criterionGrades, { rev: 2, parents: revived.parents.criterionGrades }),
        ])),
      ];
    },
  },
  {
    group: 'parents',
    name: 'a parent and `by` name a row and a device, not a path below them',
    real: null,
    arrange: async (client) => {
      const { gradeScales, grades } = family().keys;
      const living = rowKey('gradeScales');
      await pushed(client, 'A', [upsert(gradeScales), upsert(living)]);
      await pushed(client, 'A', [tombstone(gradeScales)]);
      return { deleted: gradeScales, living, key: grades };
    },
    refused: async (client, { deleted, living, key }) => [
      refusal('a field of a deleted parent', await write(client, [upsert(key, { parents: [`${deleted}/c`] })])),
      refusal('p2 below a row', await write(client, [upsert(key, { parents: [living, `${living}/c`] })])),
      refusal('p3 below a row', await write(client, [upsert(key, { parents: [living, living, `${living}/c`] })])),
      refusal('by with a slash at its beginning', await write(client, [upsert(key, { parents: [living], by: '/d1' })])),
      refusal('by with a slash at its end', await write(client, [upsert(key, { parents: [living], by: 'd1/' })])),
    ],
    control: async (client, { living, key }) => [acceptance('the parent itself', await write(client, [upsert(key, { parents: [living, living, living] })]))],
  },
  {
    group: 'parents',
    // A living row's parents have to exist; nothing else bounds what a tombstone names.
    name: 'what a tombstone names as a parent is no longer than a key and stays in its alphabet',
    real: null,
    refused: async (client) => {
      const results = [];
      for (const field of ['p1', 'p2', 'p3']) {
        for (const [what, value] of [[`of ${KEY + 1}`, 'x'.repeat(KEY + 1)], ['with a slash', 'a/b'], ['that is a number', 5]]) {
          results.push(refusal(`${field} ${what}`, await write(client, [tombstone(rowKey('students'), { rev: 1, extra: { [field]: value } })])));
        }
      }
      return results;
    },
    control: async (client) => {
      const results = [];
      for (const field of ['p1', 'p2', 'p3']) {
        const extra = { [field]: `a!~_-${'x'.repeat(KEY - 5)}` };
        results.push(acceptance(`${field} of ${KEY}`, await write(client, [tombstone(rowKey('students'), { rev: 1, extra })])));
      }
      return results;
    },
  },
  {
    group: 'parents',
    name: 'a row cannot be removed, only tombstoned',
    real: null,
    arrange: async (client) => {
      const key = rowKey('classes');
      await pushed(client, 'A', [upsert(key)]);
      return { key };
    },
    refused: async (client, { key }) => {
      const response = await write(client, [{ [`rows/${key}`]: null }]);
      const intact = (await client.peek(`${userPath(client, 'A')}/rows/${key}`)) !== null;
      return [refusal('hard delete', response, { intact })];
    },
    control: async (client, { key }) => [acceptance('tombstone', await write(client, [tombstone(key)]))],
  },
  {
    group: 'parents',
    name: 'no single field of a row can be removed',
    real: null,
    arrange: async (client) => {
      const { keys, rows } = family();
      const deleted = rowKey('students');
      await pushed(client, 'A', [...rows(), upsert(deleted)]);
      await pushed(client, 'A', [tombstone(deleted)]);
      return { keys, deleted };
    },
    refused: async (client, { keys, deleted }) => {
      const removals = [[deleted, 'deletedAt', 3], ...['p1', 'v/name', 'v', 'c', 'by'].map((field) => [keys.grades, field, 2])];
      const results = [];
      for (const [key, field, rev] of removals) {
        const path = `${userPath(client, 'A')}/rows/${key}/${field}`;
        const alone = await push(client, 'A', { [`rows/${key}/${field}`]: null });
        const renewed = await write(client, [rowPaths(key, { rev, updatedAt: NOW, [field]: null })]);
        const intact = (await client.peek(path)) !== null;
        results.push(refusal(`${field} alone`, alone, { intact }), refusal(`${field} with a new rev`, renewed, { intact }));
      }
      return results;
    },
    control: async (client, { keys }) => [
      acceptance('the same rows with a new value', await write(client, [rowPaths(keys.grades, { rev: 2, updatedAt: NOW, 'v/name': 'new' })])),
    ],
  },
  {
    group: 'parents',
    name: 'an upsert has to clear the tombstone',
    real: null,
    arrange: async (client) => {
      const key = rowKey('classes');
      await pushed(client, 'A', [upsert(key)]);
      await pushed(client, 'A', [tombstone(key)]);
      return { key };
    },
    refused: async (client, { key }) => {
      const rows = upsert(key, { rev: 3 });
      delete rows[`rows/${key}/deletedAt`];
      return [
        refusal('no deletedAt: null', await write(client, [rows])),
        refusal('an old literal deletedAt', await write(client, [{ ...rows, [`rows/${key}/deletedAt`]: 1 }])),
        refusal('a row written by a client clock', await write(client, [{ ...rows, [`rows/${key}/deletedAt`]: null, [`rows/${key}/updatedAt`]: Date.now() }])),
      ];
    },
    control: async (client, { key }) => [
      acceptance('with deletedAt: null', await write(client, [upsert(key, { rev: 3 })])),
    ],
  },
];
