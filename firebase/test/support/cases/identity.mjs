import { acceptance, refusal } from '../runner.mjs';
import { NOW, acceptedTerms, batch, push, pushed, rowKey, seedTerms, upsert, userPath } from '../sync.mjs';

const ack = (seq = 1) => ({ 'meta/acks/d9': { seq, batch: 'b', at: NOW } });

/**
 * Each meta path alone: in a batch, any one refused path would hide the others. The epoch comes last,
 * because an ack without one is only accepted while the tree has none. Needs `seedTerms`, for the epoch.
 */
const metaPaths = () => [
  ['ack', ack()],
  ['device entry', { 'meta/devices/d9': { lastSeen: NOW } }],
  ['doorbell', { 'meta/lastWrite': NOW }],
  ['terms', acceptedTerms(2)],
  ['epoch', { 'meta/epoch': 1 }],
];

const read = (client, role, as = role, provider) =>
  client.send('GET', userPath(client, role), { token: client.token(as, provider) });

export const identity = [
  {
    group: 'identity',
    name: 'the first epoch is 1',
    real: 'adapted',
    // With an epoch already there, `epoch 2` would be refused for its ack and the rule never asked.
    arrange: async (client) => {
      const epoch = await client.peek(`${userPath(client, 'A')}/meta/epoch`);
      if (epoch !== null && epoch !== undefined) throw new Error('This case needs a tree without an epoch');
    },
    refused: async (client) => [
      refusal('epoch 2', await push(client, 'A', await batch(client, 'A', [upsert(rowKey('classes'))], { epoch: 2 }))),
    ],
    control: async (client) => [
      acceptance('epoch 1', await push(client, 'A', await batch(client, 'A', [upsert(rowKey('classes'))]))),
    ],
  },
  {
    group: 'identity',
    name: 'the epoch is written only once',
    real: 'adapted',
    arrange: (client) => pushed(client, 'A', [upsert(rowKey('classes'))]),
    refused: async (client) => [
      refusal('the same epoch again', await push(client, 'A', { 'meta/epoch': 1 })),
      refusal('a raised epoch', await push(client, 'A', { 'meta/epoch': 2 })),
      refusal('the epoch removed', await push(client, 'A', { 'meta/epoch': null })),
    ],
    control: async (client) => [
      acceptance('a batch without epoch', await push(client, 'A', await batch(client, 'A', [upsert(rowKey('classes'))]))),
    ],
  },
  {
    group: 'identity',
    name: 'signed out sees and writes nothing',
    real: 'adapted',
    arrange: (client) => pushed(client, 'A', [upsert(rowKey('classes'))]),
    refused: async (client) => [
      refusal('read without token', await client.send('GET', userPath(client, 'A'))),
      refusal('write without token', await client.send('PATCH', userPath(client, 'A'), { body: await batch(client, 'A', [upsert(rowKey('classes'))]) })),
    ],
    control: async (client) => [
      acceptance('read as the user', await read(client, 'A')),
      acceptance('write as the user', await push(client, 'A', await batch(client, 'A', [upsert(rowKey('classes'))]))),
    ],
  },
  {
    group: 'identity',
    name: 'another user sees and writes nothing',
    real: 'adapted',
    arrange: (client) => pushed(client, 'A', [upsert(rowKey('classes'))]),
    refused: async (client) => [
      refusal('read by another uid', await read(client, 'A', 'B')),
      refusal('write by another uid', await client.send('PATCH', userPath(client, 'A'), {
        token: client.token('B'),
        body: await batch(client, 'A', [upsert(rowKey('classes'))]),
      })),
    ],
    control: async (client) => [
      acceptance('read by the owner', await read(client, 'A')),
      acceptance('write by the owner', await push(client, 'A', await batch(client, 'A', [upsert(rowKey('classes'))]))),
    ],
  },
  {
    group: 'identity',
    name: 'another user writes none of the meta paths of an empty tree',
    real: null,
    arrange: (client) => seedTerms(client, 'A'),
    refused: async (client) => {
      const results = [];
      for (const [what, body] of metaPaths()) {
        results.push(refusal(what, await client.send('PATCH', userPath(client, 'A'), { token: client.token('B'), body })));
      }
      return results;
    },
    control: async (client) => {
      const results = [];
      for (const [what, body] of metaPaths()) results.push(acceptance(what, await push(client, 'A', body)));
      return results;
    },
  },
  {
    group: 'identity',
    name: 'the deletion marker is private and the switches need a sign-in',
    real: null,
    arrange: (client) => client.seed(`/accountState/${client.uid('A')}`, { deleting: 1 }),
    refused: async (client) => [
      refusal('marker of another user', await client.send('GET', `/accountState/${client.uid('A')}`, { token: client.token('B') })),
      refusal('/config/sync signed out', await client.send('GET', '/config/sync')),
      refusal('/config/sharing signed out', await client.send('GET', '/config/sharing')),
      refusal('a shared item signed out', await client.send('GET', '/shared/v1/items/any')),
      refusal('the search index signed out', await client.send('GET', '/shared/v1/index/rubrics')),
    ],
    control: async (client) => [
      acceptance('own marker', await client.send('GET', `/accountState/${client.uid('A')}`, { token: client.token('A') })),
      acceptance('/config/sync', await client.send('GET', '/config/sync', { token: client.token('A') })),
      acceptance('/config/sharing', await client.send('GET', '/config/sharing', { token: client.token('A') })),
      acceptance('a shared item', await client.send('GET', '/shared/v1/items/any', { token: client.token('A') })),
      acceptance('the search index', await client.send('GET', '/shared/v1/index/rubrics', { token: client.token('A') })),
    ],
  },
  {
    group: 'identity',
    name: 'an anonymous user has no access to /users',
    real: 'unmodified',
    // Not as A: the accepted twin writes an epoch, and `the first epoch is 1` needs A's tree without one.
    arrange: async (client) => {
      await seedTerms(client, 'B');
      return { body: await batch(client, 'B', [upsert(rowKey('classes'))]) };
    },
    refused: async (client, { body }) => [
      refusal('anonymous read', await read(client, 'B', 'B', 'anonymous')),
      refusal('anonymous write', await push(client, 'B', body, 'anonymous')),
      refusal('anonymous doorbell', await push(client, 'B', { 'meta/lastWrite': NOW }, 'anonymous')),
      refusal('anonymous epoch', await push(client, 'B', { 'meta/epoch': 1 }, 'anonymous')),
      refusal('anonymous terms', await push(client, 'B', acceptedTerms(2), 'anonymous')),
      refusal('anonymous ack', await push(client, 'B', ack(), 'anonymous')),
      refusal('anonymous device entry', await push(client, 'B', { 'meta/devices/d9': { lastSeen: NOW } }, 'anonymous')),
    ],
    control: async (client, { body }) => [
      acceptance('the same anonymous token on /config/sync', await client.send('GET', '/config/sync', { token: client.token('B', 'anonymous') })),
      acceptance('the same write signed in', await push(client, 'B', body, 'signed')),
    ],
  },
  ...['unconfirmed', 'passwordWithoutClaim', 'passwordTextClaim'].map((session) => ({
    group: 'identity',
    name: `an email address that is not confirmed does not sync: ${session}`,
    real: null,
    arrange: async (client) => {
      for (const role of ['A', 'Control0', 'Control1', 'Control2', 'Control3']) await seedTerms(client, role);
    },
    refused: async (client) => {
      const results = [refusal('read', await read(client, 'A', 'A', session))];
      // Each path alone, on an empty tree. A row cannot be sent alone: it needs the ack and the doorbell of its request.
      for (const [what, body] of metaPaths()) results.push(refusal(what, await push(client, 'A', body, session)));
      await push(client, 'A', { 'meta/epoch': 1 });
      const row = await batch(client, 'A', [upsert(rowKey('classes'))]);
      results.push(refusal('batch', await push(client, 'A', row, session)));
      return results;
    },
    control: async (client) => {
      const results = [];
      for (const [i, accepted] of ['confirmed', 'signed', 'googleUnverified', 'apple'].entries()) {
        const role = `Control${i}`;
        for (const [what, body] of metaPaths()) results.push(acceptance(`${accepted}: ${what}`, await push(client, role, body, accepted)));
        results.push(acceptance(`${accepted}: batch`, await push(client, role, await batch(client, role, [upsert(rowKey('classes'))]), accepted)));
        results.push(acceptance(`${accepted}: read`, await read(client, role, role, accepted)));
      }
      return results;
    },
  })),
];
