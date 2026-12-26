// Ways around review, the rate limit and ownership. Each is one request a modified client could send.
import { acceptance, refusal } from '../runner.mjs';
import { SHARED, allowPublish, publication, published, share } from '../sharing.mjs';
import { NOW, newId } from '../sync.mjs';

const own = (client, role, method, path, body) => client.send(method, `${SHARED}/${path}`, { token: client.token(role), body });

export const bypass = [
  {
    group: 'bypass',
    name: 'a pending item cannot be put into search by its owner',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A', { anonymous: true }) }),
    refused: async (client, { id }) => [
      refusal('signed in later', await share(client, 'A', { [`index/rubrics/${id}`]: { country: 'DE', name: 'Essay', createdAt: NOW } })),
    ],
    control: async (client) => {
      await allowPublish(client, 'A');
      return [acceptance('a signed-in publish is searchable at once', await share(client, 'A', publication(client, 'A')))];
    },
  },
  {
    group: 'bypass',
    name: 'no pending entry is added to an existing item',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => [
      refusal('queued again', await share(client, 'A', { [`pending/${id}`]: { type: 'rubrics', country: 'DE', name: 'Essay', createdAt: NOW } })),
    ],
    control: async (client) => {
      await allowPublish(client, 'A');
      return [acceptance('with a new item', await share(client, 'A', publication(client, 'A', { anonymous: true }), 'anonymous'))];
    },
  },
  {
    group: 'bypass',
    name: 'an item without an owner cannot be claimed',
    real: null,
    arrange: async (client) => {
      const id = newId('curated');
      await client.seed(`${SHARED}/items/${id}`, { type: 'rubrics', curated: true });
      return { id, mine: await published(client, 'B') };
    },
    refused: async (client, { id }) => [
      refusal('claim', await own(client, 'B', 'PUT', `owners/${id}`, client.uid('B'))),
      refusal('delete', await own(client, 'B', 'DELETE', `items/${id}`)),
    ],
    control: async (client, { mine }) => [
      acceptance('an owner entry that is one\'s own', await own(client, 'B', 'PUT', `owners/${mine}`, client.uid('B'))),
      acceptance('delete of an own item', await own(client, 'B', 'DELETE', `items/${mine}`)),
    ],
  },
  {
    group: 'bypass',
    name: 'an owner entry stays text',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => [refusal('a number', await own(client, 'A', 'PUT', `owners/${id}`, 1))],
    control: async (client, { id }) => [acceptance('a uid', await own(client, 'A', 'PUT', `owners/${id}`, client.uid('B')))],
  },
  {
    group: 'bypass',
    name: 'another user cannot delete or replace the item alone',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => {
      await allowPublish(client, 'A');
      const replacement = publication(client, 'A', { id, name: 'Changed', searchable: false })[`items/${id}`];
      return [
        refusal('delete by another user', await own(client, 'B', 'DELETE', `items/${id}`)),
        refusal('replaced by its owner', await share(client, 'A', { [`items/${id}`]: replacement, [`rate/${client.uid('A')}`]: { at: NOW, id } })),
      ];
    },
    control: async (client, { id }) => [acceptance('delete by the owner', await own(client, 'A', 'DELETE', `items/${id}`))],
  },
  {
    group: 'bypass',
    name: 'the rate entry cannot be removed or back-dated',
    real: null,
    arrange: (client) => published(client, 'A'),
    refused: async (client) => [
      refusal('removed', await own(client, 'A', 'DELETE', `rate/${client.uid('A')}`)),
      refusal('back-dated', await own(client, 'A', 'PUT', `rate/${client.uid('A')}`, { at: Date.now() - 60_000, id: 'x' })),
      refusal('an id that is a number', await own(client, 'A', 'PUT', `rate/${client.uid('A')}`, { at: NOW, id: 1 })),
    ],
    control: async (client) => [
      acceptance('set to the server time', await own(client, 'A', 'PUT', `rate/${client.uid('A')}`, { at: NOW, id: 'x' })),
    ],
  },
  {
    group: 'bypass',
    name: 'a deleted account publishes nothing',
    real: null,
    arrange: async (client) => {
      await client.seed(`/accountState/${client.uid('C')}`, { deleting: 1 });
    },
    refused: async (client) => {
      await allowPublish(client, 'C');
      return [refusal('publish', await share(client, 'C', publication(client, 'C')))];
    },
    control: async (client) => {
      await allowPublish(client, 'A');
      return [acceptance('publish without a marker', await share(client, 'A', publication(client, 'A')))];
    },
  },
];
