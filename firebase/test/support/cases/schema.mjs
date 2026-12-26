import { acceptance, refusal } from '../runner.mjs';
import { batch, push, pushed, rowKey, upsert } from '../sync.mjs';

const write = async (client, key, options) => push(client, 'A', await batch(client, 'A', [upsert(key, options)]));

export const schema = [
  {
    group: 'schema',
    name: 'a row is never overwritten with an older schema',
    real: null,
    arrange: async (client) => {
      const key = rowKey('classes');
      await pushed(client, 'A', [upsert(key, { s: 2 })]);
      return { key };
    },
    refused: async (client, { key }) => [refusal('lower s', await write(client, key, { rev: 2, s: 1 }))],
    control: async (client, { key }) => [
      acceptance('equal s', await write(client, key, { rev: 2, s: 2 })),
      acceptance('higher s', await write(client, key, { rev: 3, s: 3 })),
    ],
  },
  {
    group: 'schema',
    name: 'minWriteSchema keeps old apps out',
    real: null,
    arrange: async (client) => {
      await client.seed('/config/sync/minWriteSchema', 3);
      return { key: rowKey('classes') };
    },
    refused: async (client, { key }) => [refusal('s below the minimum', await write(client, key, { s: 2 }))],
    control: async (client, { key }) => [acceptance('s equal to the minimum', await write(client, key, { s: 3 }))],
  },
  {
    group: 'schema',
    name: 'pushEnabled false stops row writes',
    real: null,
    arrange: async (client) => {
      await client.seed('/config/sync/pushEnabled', false);
      return { key: rowKey('classes'), other: rowKey('classes') };
    },
    refused: async (client, { key }) => [refusal('pushEnabled false', await write(client, key))],
    control: async (client, { key, other }) => {
      await client.seed('/config/sync/pushEnabled', true);
      const enabled = acceptance('pushEnabled true', await write(client, key));
      await client.seed('/config/sync/pushEnabled', null);
      return [enabled, acceptance('pushEnabled absent', await write(client, other))];
    },
  },
];
