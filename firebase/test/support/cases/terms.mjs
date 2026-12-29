// The accepted version of the sharing rules (sharing-moderation.md).
import { acceptance, refusal } from '../runner.mjs';
import { SHARED, allowPublish, markDeleted, publication, published, share } from '../sharing.mjs';
import { NOW } from '../sync.mjs';

const send = async (client, role, options) => {
  await allowPublish(client, role);
  return share(client, role, await publication(client, role, options));
};

const accept = (client, role, body = { v: 1, at: NOW }, whose = role) => share(client, role, { [`terms/${client.uid(whose)}`]: body });

const demand = (client, version) => client.seed('/config/sharing/termsVersion', version);

export const terms = [
  {
    group: 'terms',
    name: 'nothing is published without the accepted rules, version 1 while the server names none',
    real: null,
    refused: async (client) => [
      refusal('not accepted', await send(client, 'A', { rulesVersion: null })),
      refusal('version 2', await send(client, 'A', { rulesVersion: 2 })),
      refusal('version 0', await send(client, 'A', { rulesVersion: 0 })),
      refusal('the version as text', await send(client, 'A', { rulesVersion: '1' })),
    ],
    control: async (client) => [
      acceptance('accepted in the same request', await send(client, 'A', { rulesVersion: 1 })),
      acceptance('accepted before', await send(client, 'A', { rulesVersion: null })),
    ],
  },
  {
    group: 'terms',
    name: 'a new version of the rules has to be accepted again',
    real: null,
    arrange: async (client) => {
      await published(client, 'A');
      await demand(client, 2);
    },
    refused: async (client) => [
      refusal('version 1 accepted earlier', await send(client, 'A', { rulesVersion: null })),
      refusal('version 1 accepted now', await send(client, 'A', { rulesVersion: 1 })),
    ],
    control: async (client) => {
      const response = await send(client, 'A', { rulesVersion: 2 });
      return [acceptance('version 2', response, { holds: (await client.peek(`${SHARED}/terms/${client.uid('A')}/v`)) === 2 })];
    },
  },
  {
    group: 'terms',
    // Why firebase/AGENTS.md asks for a number: anything else stops publishing for everyone.
    name: 'a demanded version that is text is met by nobody',
    real: null,
    arrange: (client) => demand(client, '1'),
    refused: async (client) => [
      refusal('the number', await send(client, 'A', { rulesVersion: 1 })),
      refusal('the same text', await send(client, 'A', { rulesVersion: '1' })),
    ],
    control: async (client) => {
      await demand(client, 1);
      return [acceptance('the number, demanded as one', await send(client, 'A', { rulesVersion: 1 }))];
    },
  },
  {
    group: 'terms',
    name: 'an acceptance holds the version and the server time only, of oneself',
    real: null,
    arrange: async (client) => {
      const response = await accept(client, 'B');
      if (response.status !== 200) throw new Error(`Arranging the acceptance failed: ${response.status}`);
    },
    refused: async (client) => [
      refusal('no version', await accept(client, 'A', { at: NOW })),
      refusal('no time', await accept(client, 'A', { v: 1 })),
      refusal('a version the server does not ask for', await accept(client, 'A', { v: 2, at: NOW })),
      refusal('a time of the client', await accept(client, 'A', { v: 1, at: 1 })),
      refusal('an unknown field', await accept(client, 'A', { v: 1, at: NOW, extra: 'x' })),
      refusal('for another user', await accept(client, 'A', { v: 1, at: NOW }, 'C')),
      refusal('the version alone, with the old time', await share(client, 'B', { [`terms/${client.uid('B')}/v`]: 1 })),
    ],
    control: async (client) => [acceptance('complete', await accept(client, 'A')), acceptance('again', await accept(client, 'B'))],
  },
  {
    group: 'terms',
    name: 'nobody reads who accepted what',
    real: null,
    arrange: (client) => published(client, 'A'),
    refused: async (client) => [
      refusal('the own one', await client.send('GET', `${SHARED}/terms/${client.uid('A')}`, { token: client.token('A') })),
      refusal('all', await client.send('GET', `${SHARED}/terms`, { token: client.token('A') })),
    ],
    control: async (client) => [
      acceptance('the version the server demands', await client.send('GET', '/config/sharing', { token: client.token('A') })),
    ],
  },
  {
    group: 'terms',
    name: 'an acceptance goes only with the account, and none comes after it',
    real: null,
    arrange: async (client) => {
      await published(client, 'A');
      await published(client, 'C');
      await markDeleted(client, 'C');
      await markDeleted(client, 'D');
    },
    refused: async (client) => [
      refusal('removed without a marker', await accept(client, 'A', null)),
      refusal('changed after the marker', await accept(client, 'C')),
      refusal('a first one after the marker', await accept(client, 'D')),
      refusal('removed by another user', await accept(client, 'D', null, 'C')),
    ],
    control: async (client) => {
      const removed = await accept(client, 'C', null);
      return [
        acceptance('removed after the marker', removed, { holds: (await client.peek(`${SHARED}/terms/${client.uid('C')}`)) === null }),
        acceptance('removed again, as after a lost answer', await accept(client, 'C', null)),
      ];
    },
  },
];
