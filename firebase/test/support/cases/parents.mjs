import { acceptance, refusal } from '../runner.mjs';
import { NOW, batch, push, pushed, rowKey, tombstone, upsert, userPath } from '../sync.mjs';

const write = async (client, rows) => push(client, 'A', await batch(client, 'A', rows));

export const parents = [
  {
    group: 'parents',
    name: 'every parent has to exist',
    real: null,
    arrange: async (client) => {
      const parent = rowKey('classes');
      await pushed(client, 'A', [upsert(parent)]);
      return { parent, missing: rowKey('classes') };
    },
    refused: async (client, { parent, missing }) => [
      refusal('missing p1', await write(client, [upsert(rowKey('students'), { parents: [missing] })])),
      refusal('missing p2', await write(client, [upsert(rowKey('students'), { parents: [parent, missing] })])),
      refusal('missing p3', await write(client, [upsert(rowKey('students'), { parents: [parent, parent, missing] })])),
    ],
    control: async (client, { parent }) => [
      acceptance('all three exist', await write(client, [upsert(rowKey('students'), { parents: [parent, parent, parent] })])),
    ],
  },
  {
    group: 'parents',
    name: 'a deleted parent takes no children, in any position',
    real: null,
    arrange: async (client) => {
      const alive = [rowKey('classes'), rowKey('students'), rowKey('rubrics')];
      const deleted = rowKey('classes');
      await pushed(client, 'A', [...alive.map((key) => upsert(key)), upsert(deleted)]);
      await pushed(client, 'A', [tombstone(deleted)]);
      return { alive, deleted };
    },
    refused: async (client, { alive, deleted }) => {
      const results = [];
      for (const position of [0, 1, 2]) {
        const parentsOfChild = alive.map((key, i) => (i === position ? deleted : key));
        const response = await write(client, [upsert(rowKey('rosterRows'), { parents: parentsOfChild })]);
        results.push(refusal(`deleted p${position + 1}`, response));
      }
      return results;
    },
    control: async (client, { alive }) => [
      acceptance('the other parents alive', await write(client, [upsert(rowKey('rosterRows'), { parents: alive })])),
    ],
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
