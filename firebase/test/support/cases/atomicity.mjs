import { acceptance, refusal } from '../runner.mjs';
import { batch, push, pushed, rowKey, tombstone, upsert, userPath } from '../sync.mjs';

export const atomicity = [
  {
    group: 'atomicity',
    name: 'one bad row refuses the whole batch and nothing is written',
    real: 'adapted',
    arrange: async (client) => ({ good: [rowKey('classes'), rowKey('classes'), rowKey('classes')], bad: rowKey('classes') }),
    refused: async (client, { good, bad }) => {
      const meta = `${userPath(client, 'A')}/meta`;
      const before = await client.peek(meta);
      const rows = [upsert(good[0]), upsert(good[1]), upsert(bad, { rev: 5 }), upsert(good[2])];
      const response = await push(client, 'A', await batch(client, 'A', rows));
      const written = await Promise.all(good.map((key) => client.peek(`${userPath(client, 'A')}/rows/${key}`)));
      const intact = written.every((row) => row === null) && JSON.stringify(await client.peek(meta)) === JSON.stringify(before);
      return [refusal('one row with a wrong rev among good ones', response, { intact })];
    },
    control: async (client, { good }) => [
      acceptance('the complete batch', await push(client, 'A', await batch(client, 'A', good.map((key) => upsert(key))))),
    ],
  },
  {
    group: 'atomicity',
    name: 'child and parent are created in one batch',
    real: 'adapted',
    arrange: async () => ({ parent: rowKey('gradeScales'), child: rowKey('grades') }),
    refused: async (client, { parent, child }) => [
      refusal('the child without its parent', await push(client, 'A', await batch(client, 'A', [upsert(child, { parents: [parent] })]))),
    ],
    control: async (client, { parent, child }) => [
      acceptance('both in one batch', await push(client, 'A', await batch(client, 'A', [upsert(child, { parents: [parent] }), upsert(parent)]))),
    ],
  },
  {
    group: 'atomicity',
    name: 'child and parent are revived in one batch',
    real: 'adapted',
    arrange: async (client) => {
      const parent = rowKey('gradeScales');
      const child = rowKey('grades');
      await pushed(client, 'A', [upsert(parent), upsert(child, { parents: [parent] })]);
      await pushed(client, 'A', [tombstone(parent), tombstone(child)]);
      return { parent, child };
    },
    refused: async (client, { parent, child }) => [
      refusal('the child alone', await push(client, 'A', await batch(client, 'A', [upsert(child, { rev: 3, parents: [parent] })]))),
    ],
    control: async (client, { parent, child }) => [
      acceptance('both in one batch', await push(client, 'A', await batch(client, 'A', [upsert(parent, { rev: 3 }), upsert(child, { rev: 3, parents: [parent] })]))),
    ],
  },
  {
    group: 'atomicity',
    name: 'overlapping paths in one batch are a bad request',
    real: 'adapted',
    arrange: async () => ({ key: rowKey('classes') }),
    refused: async (client, { key }) => {
      const body = await batch(client, 'A', [upsert(key)]);
      body[`rows/${key}`] = { c: 'classes' };
      return [refusal('a node and a field below it', await push(client, 'A', body), { expected: 400 })];
    },
    control: async (client, { key }) => [
      acceptance('without the overlap', await push(client, 'A', await batch(client, 'A', [upsert(key)]))),
    ],
  },
];
