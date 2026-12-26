// Account deletion (architecture 13.3).
import { acceptance, refusal } from '../runner.mjs';
import { NOW, batch, push, pushed, rowKey, upsert, userPath } from '../sync.mjs';

const marker = (client, role) => `/accountState/${client.uid(role)}`;

const mark = (client, role, value = { deleting: NOW }) =>
  client.send('PUT', marker(client, role), { token: client.token(role), body: value });

const removeTree = (client, role) => client.send('DELETE', userPath(client, role), { token: client.token(role) });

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
];
