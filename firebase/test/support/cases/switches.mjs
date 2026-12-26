import { acceptance, refusal } from '../runner.mjs';
import { allowPublish, publication, published, removal, share } from '../sharing.mjs';

const tryPublish = async (client, anonymous) => {
  await allowPublish(client, 'A');
  return share(client, 'A', publication(client, 'A', { anonymous }), anonymous ? 'anonymous' : 'signed');
};

export const switches = [
  {
    group: 'switches',
    name: 'enabled false stops publishing',
    real: null,
    arrange: (client) => client.seed('/config/sharing/enabled', false),
    refused: async (client) => [
      refusal('signed in', await tryPublish(client, false)),
      refusal('anonymous', await tryPublish(client, true)),
    ],
    control: async (client) => {
      await client.seed('/config/sharing/enabled', true);
      return [acceptance('enabled again', await tryPublish(client, false))];
    },
  },
  {
    group: 'switches',
    name: 'anonymousEnabled false stops anonymous publishing only',
    real: null,
    arrange: (client) => client.seed('/config/sharing/anonymousEnabled', false),
    refused: async (client) => [refusal('anonymous', await tryPublish(client, true))],
    control: async (client) => [acceptance('signed in', await tryPublish(client, false))],
  },
  {
    group: 'switches',
    name: 'stop sharing works while switched off',
    real: null,
    arrange: async (client) => {
      const id = await published(client, 'A');
      const queued = await published(client, 'B', { anonymous: true });
      await client.seed('/config/sharing', { enabled: false, anonymousEnabled: false });
      return { id, queued };
    },
    refused: async (client) => [refusal('publish', await tryPublish(client, false))],
    control: async (client, { id, queued }) => [
      acceptance('signed in', await share(client, 'A', removal(client.uid('A'), id))),
      acceptance('anonymous', await share(client, 'B', removal(client.uid('B'), queued), 'anonymous')),
    ],
  },
];
