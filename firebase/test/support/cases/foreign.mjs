// Writes to other people's data and to the switches.
import { acceptance, refusal } from '../runner.mjs';
import { SHARED, published, report, share } from '../sharing.mjs';
import { NOW, rowKey, userPath } from '../sync.mjs';

const as = (client, role, method, path, body) => client.send(method, path, { token: client.token(role), body });

const marker = (client, role) => `/accountState/${client.uid(role)}`;

export const foreign = [
  {
    group: 'foreign',
    name: 'no client writes the switches',
    real: 'adapted',
    refused: async (client) => [
      refusal('/config/sync', await as(client, 'A', 'PUT', '/config/sync/pushEnabled', false)),
      refusal('/config/sharing', await as(client, 'A', 'PUT', '/config/sharing/enabled', false)),
    ],
    control: async (client) => [
      acceptance('the same client reads /config/sync', await as(client, 'A', 'GET', '/config/sync')),
      acceptance('the same client reads /config/sharing', await as(client, 'A', 'GET', '/config/sharing')),
    ],
  },
  {
    // The third user: its marker blocks every later write of that uid.
    group: 'foreign',
    name: 'only its user writes the deletion marker, with the server time',
    real: 'adapted',
    refused: async (client) => [
      refusal('for another uid', await as(client, 'A', 'PUT', marker(client, 'C'), { deleting: NOW })),
      refusal('a value other than now', await as(client, 'C', 'PUT', marker(client, 'C'), { deleting: 1 })),
    ],
    control: async (client) => [acceptance('own marker', await as(client, 'C', 'PUT', marker(client, 'C'), { deleting: NOW }))],
  },
  {
    group: 'foreign',
    name: 'nobody deletes the tree of another user',
    real: 'adapted',
    arrange: async (client) => {
      await client.seed(marker(client, 'C'), { deleting: Date.now() });
      await client.seed(`${userPath(client, 'C')}/rows/${rowKey('classes')}`, { c: 'classes', s: 1, rev: 1, updatedAt: 1, by: 'd1' });
    },
    refused: async (client) => {
      const response = await as(client, 'A', 'DELETE', userPath(client, 'C'));
      return [refusal('tree delete by another uid', response, { intact: (await client.peek(userPath(client, 'C'))) !== null })];
    },
    control: async (client) => [acceptance('tree delete by its user', await as(client, 'C', 'DELETE', userPath(client, 'C')))],
  },
  {
    group: 'foreign',
    name: 'only the owner touches the entries of an item',
    real: 'adapted',
    arrange: async (client) => {
      const listed = await published(client, 'A');
      // A pending entry, written the anonymous way, by the same owner.
      const queued = await published(client, 'A', { anonymous: true });
      // The item is gone and its owner entry is left, so that only the owner condition protects that entry.
      const orphan = await published(client, 'A', { searchable: false });
      await client.seed(`${SHARED}/items/${orphan}`, null);
      return { listed, queued, orphan, copy: await client.peek(`${SHARED}/byOwner/${client.uid('A')}/${listed}`) };
    },
    refused: async (client, { listed, queued, orphan, copy }) => {
      const owner = client.uid('A');
      const attempts = {
        'take over owners': { [`owners/${listed}`]: client.uid('B') },
        'delete owners': { [`owners/${orphan}`]: null },
        'rewrite the search entry': { [`index/rubrics/${listed}/nameKey`]: 'mine' },
        'delete the search entry': { [`index/rubrics/${listed}`]: null },
        'rewrite the pending entry': { [`pending/${queued}/nameKey`]: 'mine' },
        'delete the pending entry': { [`pending/${queued}`]: null },
        'rewrite "my items"': { [`byOwner/${owner}/${listed}/name`]: 'Essay' },
        'add it to the own "my items"': { [`byOwner/${client.uid('B')}/${listed}`]: copy },
        'delete "my items"': { [`byOwner/${owner}/${listed}`]: null },
      };
      const results = [];
      for (const [fault, body] of Object.entries(attempts)) results.push(refusal(fault, await share(client, 'B', body)));
      return results;
    },
    control: async (client, { listed, queued, orphan }) => {
      const owner = client.uid('A');
      return [
        acceptance('owner deletes the search entry', await share(client, 'A', { [`index/rubrics/${listed}`]: null })),
        acceptance('owner deletes the pending entry', await share(client, 'A', { [`pending/${queued}`]: null })),
        acceptance('owner deletes "my items"', await share(client, 'A', { [`byOwner/${owner}/${listed}`]: null })),
        acceptance('owner deletes owners once the item is gone', await share(client, 'A', { [`owners/${orphan}`]: null })),
      ];
    },
  },
  {
    group: 'foreign',
    name: 'the owner of an item stays private',
    real: 'adapted',
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => [refusal('read by another user', await as(client, 'B', 'GET', `${SHARED}/owners/${id}`))],
    control: async (client, { id }) => [acceptance('read by the owner', await as(client, 'A', 'GET', `${SHARED}/owners/${id}`))],
  },
  {
    group: 'foreign',
    name: 'nobody writes the rate entry of another user',
    real: 'adapted',
    refused: async (client) => [
      refusal('for another uid', await as(client, 'B', 'PUT', `${SHARED}/rate/${client.uid('A')}`, { at: NOW, id: 'x' })),
    ],
    control: async (client) => [
      acceptance('own entry', await as(client, 'A', 'PUT', `${SHARED}/rate/${client.uid('A')}`, { at: NOW, id: 'x' })),
    ],
  },
  {
    group: 'foreign',
    name: 'one report per user, under the own uid',
    real: 'adapted',
    arrange: async (client) => {
      const id = await published(client, 'A');
      return { id, first: await report(client, 'B', id) };
    },
    refused: async (client, { id }) => [
      refusal('a second report', await report(client, 'B', id)),
      refusal('under another uid', await as(client, 'B', 'PUT', `${SHARED}/reports/${id}/${client.uid('A')}`, { reason: 'spam', at: NOW })),
    ],
    control: async (client, { id, first }) => [
      acceptance('the first report', first),
      acceptance('another user reports', await report(client, 'A', id)),
    ],
  },
];
