// Account deletion (architecture 13.3).
import { acceptance, refusal } from '../runner.mjs';
import { NOW, batch, push, pushed, rowKey, upsert, userPath } from '../sync.mjs';

const marker = (client, role) => `/accountState/${client.uid(role)}`;

const mark = (client, role, value = { deleting: NOW }, session) =>
  client.send('PUT', marker(client, role), { token: client.token(role, session), body: value });

const removeTree = (client, role, session) => client.send('DELETE', userPath(client, role), { token: client.token(role, session) });

export const deletion = [
  {
    group: 'deletion',
    name: 'the tree goes only after the deletion marker',
    real: null,
    arrange: (client) => pushed(client, 'C', [upsert(rowKey('classes'))]),
    refused: async (client) => {
      const response = await removeTree(client, 'C');
      return [refusal('tree delete without marker', response, { intact: (await client.peek(userPath(client, 'C'))) !== null })];
    },
    control: async (client) => [
      acceptance('marker', await mark(client, 'C')),
      acceptance('tree delete with marker', await removeTree(client, 'C'), {
        holds: (await client.peek(userPath(client, 'C'))) === null,
      }),
    ],
  },
  {
    group: 'deletion',
    name: 'after the marker every write is refused',
    real: null,
    arrange: async (client) => {
      await client.seed(marker(client, 'C'), { deleting: Date.now() });
    },
    refused: async (client) => [
      refusal('a first batch', await push(client, 'C', await batch(client, 'C', [upsert(rowKey('classes'))]))),
      refusal('epoch', await push(client, 'C', { 'meta/epoch': 1 })),
      refusal('doorbell', await push(client, 'C', { 'meta/lastWrite': NOW })),
      refusal('ack', await push(client, 'C', { 'meta/acks/d1': { seq: 1, batch: 'b', at: NOW } })),
      refusal('device entry', await push(client, 'C', { 'meta/devices/d1': { lastSeen: NOW } })),
    ],
    control: async (client) => [
      acceptance('the same batch without a marker', await push(client, 'A', await batch(client, 'A', [upsert(rowKey('classes'))]))),
    ],
  },
  {
    group: 'deletion',
    name: 'the marker cannot be rewritten or removed',
    real: null,
    arrange: async (client) => {
      await client.seed(marker(client, 'C'), { deleting: Date.now() });
    },
    refused: async (client) => [
      refusal('written again', await mark(client, 'C')),
      refusal('removed', await client.send('DELETE', marker(client, 'C'), { token: client.token('C') })),
    ],
    control: async (client) => [
      acceptance('the first marker', await mark(client, 'A')),
      acceptance('read by its user', await client.send('GET', marker(client, 'A'), { token: client.token('A') })),
    ],
  },
  {
    group: 'deletion',
    name: 'the marker holds only its time',
    real: null,
    refused: async (client) => [
      refusal('an unknown field', await mark(client, 'C', { deleting: NOW, reason: 'x' })),
      refusal('a time as text', await mark(client, 'C', { deleting: 'now' })),
      refusal('only an unknown field', await mark(client, 'C', { reason: 'x' })),
    ],
    control: async (client) => [
      acceptance('written as an object', await mark(client, 'C')),
      acceptance('written by its path', await client.send('PUT', `${marker(client, 'A')}/deleting`, { token: client.token('A'), body: NOW })),
    ],
  },
  {
    group: 'deletion',
    // A mistyped address can never be confirmed; the account must be deletable all the same.
    name: 'an account with an unconfirmed address can be deleted',
    real: null,
    arrange: async (client) => {
      await pushed(client, 'C', [upsert(rowKey('classes'))]);
      await mark(client, 'B', { deleting: NOW }, 'unconfirmed');
    },
    refused: async (client) => [
      refusal('the tree without the marker', await removeTree(client, 'C', 'unconfirmed')),
      refusal('a push after the marker', await push(client, 'B', await batch(client, 'B', [upsert(rowKey('classes'))]), 'confirmed')),
    ],
    control: async (client) => {
      const written = await mark(client, 'C', { deleting: NOW }, 'unconfirmed');
      const read = await client.send('GET', marker(client, 'C'), { token: client.token('C', 'unconfirmed') });
      return [
        acceptance('the marker', written),
        acceptance('the marker read', read, { holds: typeof read.body?.deleting === 'number' }),
        acceptance('the tree', await removeTree(client, 'C', 'unconfirmed'), { holds: (await client.peek(userPath(client, 'C'))) === null }),
      ];
    },
  },
  {
    group: 'deletion',
    // Why the app sends one request for the whole tree and may send it again when the answer got lost.
    name: 'after the marker the tree goes as a whole, also when it is gone already',
    real: null,
    arrange: async (client) => {
      const key = rowKey('classes');
      await pushed(client, 'C', [upsert(key), upsert(rowKey('students'))]);
      await mark(client, 'C');
      return { row: `${userPath(client, 'C')}/rows/${key}` };
    },
    refused: async (client, { row }) => {
      const response = await client.send('DELETE', row, { token: client.token('C') });
      return [refusal('a single row', response, { intact: (await client.peek(row)) !== null })];
    },
    control: async (client) => [
      acceptance('the tree', await removeTree(client, 'C'), { holds: (await client.peek(userPath(client, 'C'))) === null }),
      acceptance('the empty tree', await removeTree(client, 'C')),
    ],
  },
];
