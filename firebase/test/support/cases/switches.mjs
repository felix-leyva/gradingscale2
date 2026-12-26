import { acceptance, refusal } from '../runner.mjs';
import { allowPublish, publication, published, removal, share } from '../sharing.mjs';

const tryPublish = async (client, session) => {
  await allowPublish(client, 'A');
  return share(client, 'A', publication(client, 'A', { session }), session);
};

export const switches = [
  {
    group: 'switches',
    name: 'enabled false stops publishing',
    real: null,
    arrange: (client) => client.seed('/config/sharing/enabled', false),
    refused: async (client) => [
      refusal('signed in', await tryPublish(client, 'signed')),
      refusal('anonymous', await tryPublish(client, 'anonymous')),
    ],
    control: async (client) => {
      await client.seed('/config/sharing/enabled', true);
      return [acceptance('enabled again', await tryPublish(client, 'signed'))];
    },
  },
  {
    group: 'switches',
    name: 'anonymousEnabled false stops publishing of anonymous and unconfirmed users only',
    real: null,
    arrange: (client) => client.seed('/config/sharing/anonymousEnabled', false),
    refused: async (client) => [
      refusal('anonymous', await tryPublish(client, 'anonymous')),
      refusal('email, address not confirmed', await tryPublish(client, 'unconfirmed')),
      refusal('email, without the claim', await tryPublish(client, 'passwordWithoutClaim')),
    ],
    control: async (client) => [
      acceptance('Google without the claim', await tryPublish(client, 'signed')),
      acceptance('Google, not verified', await tryPublish(client, 'googleUnverified')),
      acceptance('Apple without the claim', await tryPublish(client, 'apple')),
      acceptance('email, address confirmed', await tryPublish(client, 'confirmed')),
    ],
  },
  {
    group: 'switches',
    name: 'stop sharing works while switched off',
    real: null,
    arrange: async (client) => {
      const id = await published(client, 'A');
      const queued = await published(client, 'B', { anonymous: true });
      const unconfirmed = await published(client, 'C', { session: 'unconfirmed' });
      await client.seed('/config/sharing', { enabled: false, anonymousEnabled: false });
      return { id, queued, unconfirmed };
    },
    refused: async (client) => [refusal('publish', await tryPublish(client, 'signed'))],
    control: async (client, { id, queued, unconfirmed }) => [
      acceptance('signed in', await share(client, 'A', removal(client.uid('A'), id))),
      acceptance('anonymous', await share(client, 'B', removal(client.uid('B'), queued), 'anonymous')),
      acceptance('unconfirmed', await share(client, 'C', removal(client.uid('C'), unconfirmed), 'unconfirmed')),
    ],
  },
];
