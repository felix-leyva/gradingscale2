// Ways around review, the rate limit and ownership. Each is one request a modified client could send.
import { acceptance, refusal } from '../runner.mjs';
import { SHARED, allowPublish, approve, handOver, newShareId, publication, published, removal, share } from '../sharing.mjs';
import { NOW } from '../sync.mjs';

const own = (client, role, method, path, body) => client.send(method, `${SHARED}/${path}`, { token: client.token(role), body });

/** What an entry of the item `id` says, so that only its late arrival can refuse it. */
const entryOf = async (client, id) => ({ country: 'DE', name: 'Essay', createdAt: await client.peek(`${SHARED}/items/${id}/createdAt`) });

const there = async (client, path) => (await client.peek(`${SHARED}/${path}`)) !== null;

/** An anonymous share that passed review: the search entry now vouches for this content. */
const reviewed = async (client) => {
  const id = await published(client, 'A', { anonymous: true });
  await approve(client, id);
  await allowPublish(client, 'A');
  await allowPublish(client, 'B');
  return { id };
};

/** An anonymous publish under a given id, with no search or pending entry of its own to be refused. */
const unlisted = (client, role, id) =>
  share(client, role, publication(client, role, { id, anonymous: true, searchable: false, name: 'Not reviewed' }), 'anonymous');

export const bypass = [
  {
    group: 'bypass',
    name: 'a pending item cannot be put into search by its owner',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A', { anonymous: true }) }),
    refused: async (client, { id }) => [
      refusal('signed in later', await share(client, 'A', { [`index/rubrics/${id}`]: await entryOf(client, id) })),
    ],
    control: async (client) => {
      await allowPublish(client, 'A');
      return [acceptance('a signed-in publish is searchable at once', await share(client, 'A', publication(client, 'A')))];
    },
  },
  {
    group: 'bypass',
    name: 'nor by an email account, before or after confirming the address',
    real: null,
    arrange: async (client) => {
      const id = await published(client, 'A', { session: 'unconfirmed' });
      const given = await published(client, 'A', { session: 'unconfirmed' });
      const moved = await share(client, 'A', await handOver(client, 'A', 'B', [given]), 'unconfirmed');
      if (moved.status !== 200) throw new Error(`Arranging the hand-over failed: ${moved.status}`);
      await allowPublish(client, 'A');
      return { id, given };
    },
    refused: async (client, { id, given }) => {
      const entry = { [`index/rubrics/${id}`]: await entryOf(client, id) };
      return [
        refusal('unconfirmed', await share(client, 'A', entry, 'unconfirmed')),
        refusal('confirmed since', await share(client, 'A', entry, 'confirmed')),
        refusal('confirmed since, pending entry removed in the same request', await share(client, 'A', { ...entry, [`pending/${id}`]: null }, 'confirmed')),
        refusal('listed set to true', await share(client, 'A', { [`items/${id}/listed`]: true }, 'confirmed')),
        refusal('by the account it was handed over to', await share(client, 'B', { [`index/rubrics/${given}`]: await entryOf(client, given) })),
      ];
    },
    control: async (client, { id }) => [
      acceptance('stop sharing', await share(client, 'A', removal(client.uid('A'), id), 'confirmed')),
      acceptance('then a new publish by the confirmed account', await share(client, 'A', publication(client, 'A', { id, session: 'confirmed' }), 'confirmed')),
    ],
  },
  {
    group: 'bypass',
    name: 'no pending entry is added to an existing item',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => [
      refusal('queued again', await share(client, 'A', { [`pending/${id}`]: { type: 'rubrics', ...(await entryOf(client, id)) } })),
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
      const id = newShareId();
      await client.seed(`${SHARED}/items/${id}`, { type: 'rubrics', curated: true });
      return { id, mine: await published(client, 'B', { searchable: false }) };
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
    // Without a search entry, so that only the owner condition refuses the delete.
    arrange: async (client) => ({ id: await published(client, 'A', { searchable: false }) }),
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
  {
    group: 'bypass',
    name: 'the content behind a reviewed search entry cannot be replaced',
    real: null,
    arrange: reviewed,
    refused: async (client, { id }) => {
      const alone = await share(client, 'A', { [`items/${id}`]: null }, 'anonymous');
      return [
        refusal('delete of the item alone', alone, { intact: await there(client, `items/${id}`) }),
        refusal('other content under the id', await unlisted(client, 'A', id)),
      ];
    },
    control: async (client, { id }) => {
      const response = await share(client, 'A', removal(client.uid('A'), id), 'anonymous');
      const holds = !(await there(client, `items/${id}`)) && !(await there(client, `index/rubrics/${id}`));
      return [acceptance('delete with its search entry', response, { holds })];
    },
  },
  {
    group: 'bypass',
    name: 'nor by another user after the owner entry went',
    real: null,
    arrange: reviewed,
    refused: async (client, { id }) => {
      const both = await share(client, 'A', { [`items/${id}`]: null, [`owners/${id}`]: null }, 'anonymous');
      return [
        refusal('delete of item and owner entry', both, { intact: await there(client, `items/${id}`) }),
        refusal('publish under the id', await unlisted(client, 'B', id)),
      ];
    },
    control: async (client, { id }) => [
      acceptance('delete with its search entry', await share(client, 'A', removal(client.uid('A'), id), 'anonymous')),
      acceptance('the id is free after that', await unlisted(client, 'B', id)),
    ],
  },
  {
    group: 'bypass',
    name: 'no item is created under a leftover search or pending entry',
    real: null,
    // What an admin takedown leaves when it removes the item and not every entry of it.
    arrange: async () => ({ ids: [newShareId(), newShareId(), newShareId()] }),
    refused: async (client, { ids }) => {
      const results = [];
      for (const [i, path] of ['index/rubrics', 'index/gradeScales', 'pending'].entries()) {
        await client.seed(`${SHARED}/${path}/${ids[i]}`, { country: 'DE', name: 'Removed', createdAt: 1 });
        await allowPublish(client, 'A');
        results.push(refusal(`leftover in ${path}`, await unlisted(client, 'A', ids[i])));
      }
      return results;
    },
    control: async (client, { ids }) => {
      await client.seed(`${SHARED}/pending/${ids[2]}`, null);
      await allowPublish(client, 'A');
      return [acceptance('once the leftover is gone', await unlisted(client, 'A', ids[2]))];
    },
  },
];
