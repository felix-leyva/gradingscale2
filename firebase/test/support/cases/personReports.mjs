// Reports about the person behind a share, by their code (sharing-moderation.md).
import { acceptance, refusal } from '../runner.mjs';
import { SHARED, allowPublish, codeOf, newShareId, publication, published, removal, report, reportPerson, share } from '../sharing.mjs';
import { NOW } from '../sync.mjs';

const pathOf = (client, role, id) => `personReports/${id}/${client.uid(role)}`;

export const personReports = [
  {
    group: 'personReports',
    name: 'a person is reported by the code of the item, by any session',
    real: null,
    arrange: async (client) => {
      const removed = await published(client, 'A');
      await share(client, 'A', removal(client.uid('A'), removed));
      await published(client, 'D');
      return { removed, id: await published(client, 'A') };
    },
    refused: async (client, { id, removed }) => {
      const by = codeOf(client, 'A');
      const fresh = newShareId();
      await allowPublish(client, 'A');
      const together = { ...(await publication(client, 'A', { id: fresh })), [pathOf(client, 'A', fresh)]: { by, reason: 'person', at: NOW } };
      return [
        refusal('the code of another sharer', await reportPerson(client, 'B', id, { by: codeOf(client, 'D') })),
        refusal('an item that was removed', await reportPerson(client, 'B', removed, { by })),
        refusal('an item that was removed, without a code', await reportPerson(client, 'B', removed, { by: undefined })),
        refusal('created together with its item', await share(client, 'A', together)),
        refusal('in the name of another user', await share(client, 'B', { [pathOf(client, 'C', id)]: { by, reason: 'person', at: NOW } })),
        refusal('without a token', await client.send('PUT', `${SHARED}/${pathOf(client, 'B', id)}`, { body: { by, reason: 'person', at: NOW } })),
      ];
    },
    control: async (client, { id }) => {
      const by = codeOf(client, 'A');
      return [
        acceptance('signed in', await reportPerson(client, 'B', id, { by })),
        acceptance('anonymous', await reportPerson(client, 'C', id, { by }, 'anonymous')),
        acceptance('the item too, by the same user', await report(client, 'B', id)),
      ];
    },
  },
  {
    group: 'personReports',
    name: 'a report holds the code, a reason of at most 500 characters and the server time only',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => {
      const by = codeOf(client, 'A');
      const results = [];
      for (const [fault, change] of [
        ['no code', { by: undefined }],
        ['no reason', { reason: undefined }],
        ['a reason that is a number', { reason: 1 }],
        ['a reason of 501 characters', { reason: 'r'.repeat(501) }],
        ['no time', { at: undefined }],
        ['a time of the client', { at: 1 }],
        ['an unknown field', { extra: 'x' }],
      ]) results.push(refusal(fault, await reportPerson(client, 'B', id, { by, ...change })));
      return results;
    },
    control: async (client, { id }) => [
      acceptance('a reason of 500 characters', await reportPerson(client, 'B', id, { by: codeOf(client, 'A'), reason: 'r'.repeat(500) })),
    ],
  },
  {
    group: 'personReports',
    name: 'nobody reads who was reported',
    real: null,
    arrange: async (client) => {
      const id = await published(client, 'A');
      await reportPerson(client, 'B', id, { by: codeOf(client, 'A') });
      return { id };
    },
    refused: async (client, { id }) => [
      refusal('the own report', await client.send('GET', `${SHARED}/${pathOf(client, 'B', id)}`, { token: client.token('B') })),
      refusal('the reports of an own item', await client.send('GET', `${SHARED}/personReports/${id}`, { token: client.token('A') })),
      refusal('all', await client.send('GET', `${SHARED}/personReports`, { token: client.token('B') })),
    ],
    control: async (client, { id }) => [
      acceptance('the item', await client.send('GET', `${SHARED}/items/${id}`, { token: client.token('B') })),
    ],
  },
  {
    group: 'personReports',
    name: 'one report per item and user, which outlives the item',
    real: null,
    arrange: async (client) => {
      const id = await published(client, 'A');
      const by = codeOf(client, 'A');
      await reportPerson(client, 'B', id, { by });
      const second = await reportPerson(client, 'B', id, { by });
      const stopped = await share(client, 'A', removal(client.uid('A'), id));
      const kept = await client.peek(`${SHARED}/${pathOf(client, 'B', id)}`);
      await published(client, 'D', { id, name: 'Other' });
      return { id, second, stopped, holds: kept?.by === by };
    },
    refused: async (client, { id, second }) => {
      const path = pathOf(client, 'B', id);
      return [
        refusal('a second report of the same item', second),
        refusal('the old report deleted', await share(client, 'B', { [path]: null })),
        refusal('the reason changed without a new time', await share(client, 'B', { [`${path}/reason`]: 'offensive' })),
        refusal('the new item under the code of the old one', await reportPerson(client, 'B', id, { by: codeOf(client, 'A') })),
      ];
    },
    control: async (client, { id, stopped, holds }) => [
      acceptance('stop sharing leaves the report', stopped, { holds }),
      acceptance('the new item under its own code', await reportPerson(client, 'B', id, { by: codeOf(client, 'D') })),
    ],
  },
];
