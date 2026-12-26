// Publishing (sharing.md 3 and 4).
import { acceptance, refusal } from '../runner.mjs';
import { SHARED, allowPublish, publication, newShareId, published, removal, share } from '../sharing.mjs';

const only = (body, prefix) => Object.fromEntries(Object.entries(body).filter(([path]) => path.startsWith(prefix)));

export const publish = [
  {
    group: 'publish',
    name: 'a signed-in user publishes with a search entry',
    real: 'adapted',
    arrange: async (client) => {
      await allowPublish(client, 'A');
      const id = newShareId();
      return { id, body: publication(client, 'A', { id }) };
    },
    refused: async (client, { id, body }) => {
      const second = publication(client, 'A');
      return [
        refusal('curated', await share(client, 'A', { ...body, [`items/${id}`]: { ...body[`items/${id}`], curated: true } })),
        refusal('two items in one request', await share(client, 'A', { ...body, ...second, [`rate/${client.uid('A')}`]: body[`rate/${client.uid('A')}`] })),
        refusal('search entry without item', await share(client, 'A', only(body, 'index/'))),
        refusal('owner entry without item', await share(client, 'A', only(body, 'owners/'))),
        refusal('"my items" entry without item', await share(client, 'A', only(body, 'byOwner/'))),
        refusal('pending entry without item', await share(client, 'A', only(publication(client, 'A', { id, anonymous: true }), 'pending/'))),
      ];
    },
    control: async (client, { body }) => [acceptance('item with its entries', await share(client, 'A', body))],
  },
  {
    group: 'publish',
    name: 'an anonymous user publishes to review only',
    real: 'unmodified',
    arrange: async (client) => {
      await allowPublish(client, 'A');
      return { id: newShareId() };
    },
    refused: async (client, { id }) => [
      refusal('search entry', await share(client, 'A', publication(client, 'A', { id, listed: false }), 'anonymous')),
      refusal('listed: true', await share(client, 'A', publication(client, 'A', { id, anonymous: true, listed: true }), 'anonymous')),
    ],
    control: async (client, { id }) => [
      acceptance('into pending', await share(client, 'A', publication(client, 'A', { id, anonymous: true }), 'anonymous')),
    ],
  },
  {
    group: 'publish',
    name: 'an email account with an unconfirmed address publishes to review only',
    real: null,
    refused: async (client) => {
      const results = [];
      for (const session of ['unconfirmed', 'passwordWithoutClaim']) {
        // Each request has one fault: `listed` is right beside the search entry, the entry right beside `listed`.
        for (const [fault, options] of [['search entry', { anonymous: false, listed: false }], ['listed: true', { listed: true }]]) {
          await allowPublish(client, 'A');
          results.push(refusal(`${session}: ${fault}`, await share(client, 'A', publication(client, 'A', { session, ...options }), session)));
        }
      }
      return results;
    },
    control: async (client) => {
      const results = [];
      for (const [what, session] of [['into pending', 'unconfirmed'], ['into pending without the claim', 'passwordWithoutClaim'], ['into search once the address is confirmed', 'confirmed']]) {
        await allowPublish(client, 'A');
        results.push(acceptance(what, await share(client, 'A', publication(client, 'A', { session }), session)));
      }
      return results;
    },
  },
  {
    group: 'publish',
    name: 'a Google or Apple account publishes directly, whatever its email claim says',
    real: null,
    refused: async (client) => {
      await allowPublish(client, 'A');
      return [refusal('the same request of an unconfirmed email account', await share(client, 'A', publication(client, 'A'), 'unconfirmed'))];
    },
    control: async (client) => {
      const results = [];
      for (const [what, session] of [['Google without the claim', 'signed'], ['Google, not verified', 'googleUnverified'], ['Apple without the claim', 'apple']]) {
        await allowPublish(client, 'A');
        results.push(acceptance(what, await share(client, 'A', publication(client, 'A'), session)));
      }
      return results;
    },
  },
  {
    group: 'publish',
    name: 'an item is readable without signing in, not without a session',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => [refusal('without token', await client.send('GET', `${SHARED}/items/${id}`))],
    control: async (client, { id }) => [
      acceptance('anonymous', await client.send('GET', `${SHARED}/items/${id}`, { token: client.token('B', 'anonymous') })),
    ],
  },
  {
    group: 'publish',
    name: 'pending is unreadable for clients',
    real: 'unmodified',
    arrange: async (client) => ({ id: await published(client, 'A', { anonymous: true }) }),
    refused: async (client, { id }) => [
      refusal('one pending entry', await client.send('GET', `${SHARED}/pending/${id}`, { token: client.token('A', 'anonymous') })),
      refusal('the queue', await client.send('GET', `${SHARED}/pending`, { token: client.token('A', 'anonymous') })),
    ],
    control: async (client, { id }) => [
      acceptance('the item itself', await client.send('GET', `${SHARED}/items/${id}`, { token: client.token('A', 'anonymous') })),
    ],
  },
  {
    group: 'publish',
    name: 'a removed id is not published again on the old rate entry',
    real: 'adapted',
    arrange: async (client) => {
      const id = await published(client, 'A');
      await share(client, 'A', removal(client.uid('A'), id));
      // Old enough for the limit: only the missing new entry is left to refuse it.
      await client.seed(`${SHARED}/rate/${client.uid('A')}`, { at: Date.now() - 60_000, id });
      return { id, body: publication(client, 'A', { id }) };
    },
    refused: async (client, { body }) => [
      refusal('without a new rate entry', await share(client, 'A', Object.fromEntries(Object.entries(body).filter(([path]) => !path.startsWith('rate/'))))),
    ],
    control: async (client, { body }) => [acceptance('with a new one', await share(client, 'A', body))],
  },
];
