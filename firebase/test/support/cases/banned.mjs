import { acceptance, refusal } from '../runner.mjs';
import { allowPublish, publication, published, removal, share } from '../sharing.mjs';

const banned = (client, role) => `/banned/${client.uid(role)}`;

const tryPublish = async (client, session, options = {}) => {
  await allowPublish(client, 'A');
  return share(client, 'A', await publication(client, 'A', { session, ...options }), session);
};

export const bannedCases = [
  {
    group: 'banned',
    name: 'a banned uid cannot publish',
    real: null,
    arrange: (client) => client.seed(banned(client, 'A'), true),
    refused: async (client) => [
      refusal('signed in', await tryPublish(client, 'signed')),
      refusal('anonymous', await tryPublish(client, 'anonymous')),
      refusal('without a search entry', await tryPublish(client, 'signed', { searchable: false })),
    ],
    control: async (client) => {
      // Somebody else's ban does not stop this uid.
      await client.seed(banned(client, 'A'), null);
      await client.seed(banned(client, 'B'), true);
      return [
        acceptance('signed in', await tryPublish(client, 'signed')),
        acceptance('anonymous', await tryPublish(client, 'anonymous')),
        acceptance('without a search entry', await tryPublish(client, 'signed', { searchable: false })),
      ];
    },
  },
  {
    group: 'banned',
    name: 'any value bans, also false',
    real: null,
    arrange: (client) => client.seed(banned(client, 'A'), false),
    refused: async (client) => [refusal('publish', await tryPublish(client, 'signed'))],
    control: async (client) => {
      await client.seed(banned(client, 'A'), null);
      return [acceptance('node deleted', await tryPublish(client, 'signed'))];
    },
  },
  {
    group: 'banned',
    name: 'a banned uid can still stop sharing',
    real: null,
    arrange: async (client) => {
      const id = await published(client, 'A');
      await client.seed(banned(client, 'A'), true);
      return { id };
    },
    refused: async (client) => [refusal('publish', await tryPublish(client, 'signed'))],
    control: async (client, { id }) => [acceptance('removal', await share(client, 'A', removal(client.uid('A'), id)))],
  },
  {
    group: 'banned',
    name: 'no client reads or changes the list, not even its own entry',
    real: null,
    arrange: (client) => client.seed(banned(client, 'A'), true),
    refused: async (client) => {
      const own = { token: client.token('A') };
      return [
        refusal('read own entry', await client.send('GET', banned(client, 'A'), own)),
        refusal('read the list', await client.send('GET', '/banned', own)),
        refusal('lift own ban', await client.send('DELETE', banned(client, 'A'), own), {
          intact: (await client.peek(banned(client, 'A'))) === true,
        }),
        refusal('ban another', await client.send('PUT', banned(client, 'B'), { ...own, body: true }), {
          intact: (await client.peek(banned(client, 'B'))) === null,
        }),
      ];
    },
    // Nothing of a client is accepted here: the control is the same session on a path which is its own.
    control: async (client) => {
      const id = await client.seed(banned(client, 'A'), null).then(() => published(client, 'A'));
      return [acceptance('own owner entry', await client.send('GET', `/shared/v1/owners/${id}`, { token: client.token('A') }))];
    },
  },
];
