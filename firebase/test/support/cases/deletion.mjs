// Account deletion (architecture 13.3).
import { acceptance, refusal } from '../runner.mjs';
import { SHARED, allowPublish, publication, published, removal, share } from '../sharing.mjs';
import { NOW, acceptedTerms, batch, push, pushed, rowKey, seedTerms, upsert, userPath } from '../sync.mjs';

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
      await seedTerms(client, 'C');
      await client.seed(marker(client, 'C'), { deleting: Date.now() });
    },
    refused: async (client) => [
      refusal('a first batch', await push(client, 'C', await batch(client, 'C', [upsert(rowKey('classes'))]))),
      refusal('epoch', await push(client, 'C', { 'meta/epoch': 1 })),
      refusal('terms', await push(client, 'C', acceptedTerms(2))),
      refusal('doorbell', await push(client, 'C', { 'meta/lastWrite': NOW })),
      refusal('ack', await push(client, 'C', { 'meta/acks/d1': { seq: 1, batch: 'b', at: NOW } })),
      refusal('device entry', await push(client, 'C', { 'meta/devices/d1': { lastSeen: NOW } })),
    ],
    control: async (client) => [
      acceptance('the same batch without a marker', await push(client, 'A', await batch(client, 'A', [upsert(rowKey('classes'))]))),
      acceptance('terms without a marker', await push(client, 'A', acceptedTerms(2))),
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
  {
    group: 'deletion',
    // Why the app takes the shares offline after the marker (#138): nothing new can come in between, and what is there
    // goes without a confirmed address.
    name: 'after the marker shares can go, but none can come',
    real: null,
    arrange: async (client) => {
      const confirmed = await published(client, 'C', { session: 'confirmed' });
      const unconfirmed = await published(client, 'B', { session: 'unconfirmed' });
      await mark(client, 'C', { deleting: NOW }, 'confirmed');
      await mark(client, 'B', { deleting: NOW }, 'unconfirmed');
      await allowPublish(client, 'C');
      await allowPublish(client, 'B');
      return { confirmed, unconfirmed };
    },
    refused: async (client, { confirmed }) => {
      const stop = removal(client.uid('C'), confirmed);
      return [
        // The code and the rules' acceptance are stored already, so only the marker refuses this one.
        refusal('a new share which writes neither of them', await share(client, 'C', await publication(client, 'C', { rulesVersion: null }))),
        refusal('a new share', await share(client, 'C', await publication(client, 'C', { session: 'confirmed' }), 'confirmed')),
        refusal('a new share, unconfirmed', await share(client, 'B', await publication(client, 'B', { session: 'unconfirmed' }), 'unconfirmed')),
        refusal('stopped by another user', await share(client, 'A', stop, 'confirmed'), {
          intact: (await client.peek(`${SHARED}/items/${confirmed}`)) !== null,
        }),
      ];
    },
    control: async (client, { confirmed, unconfirmed }) => [
      acceptance('stop sharing', await share(client, 'C', removal(client.uid('C'), confirmed), 'confirmed'), {
        holds: (await client.peek(`${SHARED}/items/${confirmed}`)) === null,
      }),
      acceptance('stop sharing, unconfirmed', await share(client, 'B', removal(client.uid('B'), unconfirmed), 'unconfirmed'), {
        holds: (await client.peek(`${SHARED}/items/${unconfirmed}`)) === null,
      }),
      acceptance('a new share without a marker', await share(client, 'A', await publication(client, 'A', { session: 'confirmed' }), 'confirmed')),
    ],
  },
];
