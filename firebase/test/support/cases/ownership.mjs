import { isDeepStrictEqual } from 'node:util';
import { acceptance, refusal } from '../runner.mjs';
import { SHARED, allowPublish, handOver, newShareId, publication, published, removal, report, share } from '../sharing.mjs';

export const ownership = [
  {
    group: 'ownership',
    name: 'an item never changes',
    real: 'adapted',
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => {
      await allowPublish(client, 'A');
      return [
        refusal('one field', await share(client, 'A', { [`items/${id}/meta/name`]: 'Changed' })),
        refusal('the whole item again', await share(client, 'A', publication(client, 'A', { id, name: 'Changed' }))),
      ];
    },
    control: async (client) => [
      acceptance('the change as a new item', await share(client, 'A', publication(client, 'A', { name: 'Changed' }))),
    ],
  },
  {
    group: 'ownership',
    name: 'only the owner stops sharing',
    real: 'adapted',
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => {
      const response = await share(client, 'B', removal(client.uid('A'), id));
      const intact = (await client.peek(`${SHARED}/items/${id}`)) !== null;
      return [refusal('delete by another user', response, { intact })];
    },
    control: async (client, { id }) => [
      acceptance('delete by the owner', await share(client, 'A', removal(client.uid('A'), id)), {
        holds: (await client.peek(`${SHARED}/items/${id}`)) === null,
      }),
    ],
  },
  {
    group: 'ownership',
    name: 'after a hand-over only the new owner can delete',
    real: 'adapted',
    arrange: async (client) => {
      const id = await published(client, 'A');
      return { id, response: await share(client, 'A', await handOver(client, 'A', 'B', [id])) };
    },
    refused: async (client, { id }) => [
      refusal('delete by the old owner', await share(client, 'A', removal(client.uid('A'), id))),
      refusal('the item taken back', await share(client, 'A', { [`owners/${id}`]: client.uid('A') })),
    ],
    control: async (client, { id, response }) => [
      acceptance('the hand-over', response),
      acceptance('delete by the new owner', await share(client, 'B', removal(client.uid('B'), id))),
    ],
  },
  {
    group: 'ownership',
    name: 'an item goes only together with its search and pending entries',
    real: null,
    arrange: async (client) => ({
      rubric: await published(client, 'A'),
      scale: await published(client, 'A', { type: 'gradeScales' }),
      queued: await published(client, 'A', { anonymous: true }),
      unlisted: await published(client, 'A', { searchable: false }),
    }),
    // Stop sharing with one entry left out: everything else goes in the same request, also the other index type.
    refused: async (client, { rubric, scale, queued }) => {
      const attempts = [
        ['the search entry of a rubric stays', rubric, `index/rubrics/${rubric}`, 'signed'],
        ['the search entry of a grade scale stays', scale, `index/gradeScales/${scale}`, 'signed'],
        ['the pending entry stays', queued, `pending/${queued}`, 'anonymous'],
      ];
      const results = [];
      for (const [fault, id, kept, provider] of attempts) {
        const body = removal(client.uid('A'), id);
        delete body[kept];
        const response = await share(client, 'A', body, provider);
        results.push(refusal(fault, response, { intact: (await client.peek(`${SHARED}/items/${id}`)) !== null }));
      }
      return results;
    },
    control: async (client, { rubric, scale, queued, unlisted }) => {
      const attempts = [
        ['a signed-in owner stops sharing a rubric', rubric, 'signed'],
        ['a signed-in owner stops sharing a grade scale', scale, 'signed'],
        ['an anonymous owner stops sharing', queued, 'anonymous'],
      ];
      const results = [];
      for (const [what, id, provider] of attempts) {
        const response = await share(client, 'A', removal(client.uid('A'), id), provider);
        const left = [];
        for (const path of Object.keys(removal(client.uid('A'), id))) left.push(await client.peek(`${SHARED}/${path}`));
        results.push(acceptance(what, response, { holds: left.every((value) => value === null) }));
      }
      results.push(acceptance('an item without an entry goes alone', await share(client, 'A', { [`items/${unlisted}`]: null })));
      return results;
    },
  },
  {
    group: 'ownership',
    name: '"my shared items" is readable by its user only',
    real: 'adapted',
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client) => [
      refusal('read by another user', await client.send('GET', `${SHARED}/byOwner/${client.uid('A')}`, { token: client.token('B') })),
    ],
    control: async (client) => [
      acceptance('read by its user', await client.send('GET', `${SHARED}/byOwner/${client.uid('A')}`, { token: client.token('A') })),
    ],
  },
  {
    group: 'ownership',
    name: 'an id whose item was removed alone cannot be taken over',
    real: null,
    arrange: async (client) => {
      const id = await published(client, 'A', { searchable: false });
      // Allowed to the owner of an item without a search entry: the item goes, the owner entry stays.
      const alone = await share(client, 'A', { [`items/${id}`]: null });
      if (alone.status !== 200) throw new Error(`Arranging the delete failed: ${alone.status}`);
      await allowPublish(client, 'A');
      await allowPublish(client, 'B');
      return { id };
    },
    refused: async (client, { id }) => [
      refusal('publish under the id of another user', await share(client, 'B', publication(client, 'B', { id, searchable: false }))),
    ],
    control: async (client, { id }) => [
      acceptance('the owner publishes under it again', await share(client, 'A', publication(client, 'A', { id, searchable: false }))),
    ],
  },
  {
    group: 'ownership',
    name: 'signed out claims no id',
    real: 'adapted',
    arrange: async () => ({ id: newShareId() }),
    refused: async (client, { id }) => [
      refusal('owner entry without token', await client.send('PATCH', SHARED, { body: { [`owners/${id}`]: 'someone' } })),
    ],
    control: async (client, { id }) => {
      await allowPublish(client, 'A');
      return [acceptance('publish under the id', await share(client, 'A', publication(client, 'A', { id })))];
    },
  },
  {
    group: 'ownership',
    name: 'the old owner cannot delete the new owner\'s list entry at a hand-over',
    real: 'adapted',
    arrange: async (client) => {
      const id = await published(client, 'A');
      return {
        id,
        withoutEntry: { [`owners/${id}`]: client.uid('B'), [`byOwner/${client.uid('A')}/${id}`]: null },
      };
    },
    refused: async (client, { id, withoutEntry }) => [
      refusal('with a delete of the new owner\'s entry', await share(client, 'A', { ...withoutEntry, [`byOwner/${client.uid('B')}/${id}`]: null })),
    ],
    control: async (client, { withoutEntry }) => [acceptance('the hand-over alone', await share(client, 'A', withoutEntry))],
  },
  {
    group: 'ownership',
    name: 'an anonymous share is handed over with its list entry',
    real: null,
    arrange: async (client) => {
      const id = await published(client, 'A', { anonymous: true, city: 'Berlin' });
      return { id, listEntry: await client.peek(`${SHARED}/byOwner/${client.uid('A')}/${id}`) };
    },
    refused: async (client, { id }) => [
      refusal('by another user', await share(client, 'C', await handOver(client, 'A', 'C', [id]))),
    ],
    control: async (client, { id, listEntry }) => {
      const handedOver = await share(client, 'A', await handOver(client, 'A', 'B', [id]), 'anonymous');
      const copied = await client.peek(`${SHARED}/byOwner/${client.uid('B')}/${id}`);
      const waiting = (await client.peek(`${SHARED}/pending/${id}`)) !== null && (await client.peek(`${SHARED}/items/${id}/listed`)) === false;
      return [
        acceptance('by its owner', handedOver, { holds: waiting && isDeepStrictEqual(copied, listEntry) }),
        acceptance('the new owner stops sharing', await share(client, 'B', removal(client.uid('B'), id))),
      ];
    },
  },
  {
    group: 'ownership',
    name: 'an unconfirmed address does not limit hand-over and stop sharing',
    real: null,
    arrange: async (client) => ({
      queued: await published(client, 'A', { anonymous: true }),
      // In search since a time when the address was confirmed; a changed address is unconfirmed again.
      searchable: await published(client, 'B', { session: 'confirmed' }),
      given: await published(client, 'B', { session: 'confirmed' }),
    }),
    refused: async (client, { searchable }) => [
      refusal('stop sharing by another user', await share(client, 'C', removal(client.uid('B'), searchable), 'unconfirmed')),
      refusal('hand-over by another user', await share(client, 'C', await handOver(client, 'B', 'C', [searchable]), 'unconfirmed')),
    ],
    control: async (client, { queued, searchable, given }) => [
      acceptance('an anonymous share handed over to it', await share(client, 'A', await handOver(client, 'A', 'B', [queued]), 'anonymous')),
      acceptance('it stops sharing the pending item', await share(client, 'B', removal(client.uid('B'), queued), 'unconfirmed')),
      acceptance('it stops sharing an item in search', await share(client, 'B', removal(client.uid('B'), searchable), 'unconfirmed')),
      acceptance('it hands an item in search over', await share(client, 'B', await handOver(client, 'B', 'C', [given]), 'unconfirmed')),
    ],
  },
  {
    group: 'ownership',
    name: 'a hand-over leaves out entries without an item',
    real: null,
    arrange: async (client) => {
      const living = await published(client, 'A', { anonymous: true });
      const orphan = await published(client, 'A', { anonymous: true });
      // An admin takedown that forgot the owner's entries.
      await client.seed(`${SHARED}/items/${orphan}`, null);
      await client.seed(`${SHARED}/pending/${orphan}`, null);
      return { living, orphan };
    },
    refused: async (client, { living, orphan }) => [
      refusal('both in one request', await share(client, 'A', await handOver(client, 'A', 'B', [living, orphan]), 'anonymous')),
    ],
    control: async (client, { living, orphan }) => [
      acceptance('the living one', await share(client, 'A', await handOver(client, 'A', 'B', [living]), 'anonymous')),
      acceptance('the entries of the orphan removed', await share(client, 'A', { [`byOwner/${client.uid('A')}/${orphan}`]: null, [`owners/${orphan}`]: null }, 'anonymous')),
    ],
  },
  {
    group: 'ownership',
    name: 'the owner entry stays while the item exists',
    real: null,
    arrange: async (client) => ({
      shared: await published(client, 'A'),
      unlisted: await published(client, 'A', { searchable: false }),
    }),
    refused: async (client, { shared }) => [
      refusal('deleted alone', await share(client, 'A', { [`owners/${shared}`]: null })),
    ],
    control: async (client, { shared, unlisted }) => {
      const whole = await share(client, 'A', removal(client.uid('A'), shared));
      await share(client, 'A', { [`items/${unlisted}`]: null });
      return [
        acceptance('with the whole removal', whole, { holds: (await client.peek(`${SHARED}/owners/${shared}`)) === null }),
        acceptance('after the item went', await share(client, 'A', { [`owners/${unlisted}`]: null })),
      ];
    },
  },
  {
    group: 'ownership',
    name: 'a report counts for one version of the item',
    real: null,
    arrange: async (client) => {
      const id = await published(client, 'A');
      await report(client, 'B', id);
      const second = await report(client, 'B', id);
      await share(client, 'A', removal(client.uid('A'), id));
      await published(client, 'A', { id, name: 'Other' });
      return { id, second };
    },
    refused: async (client, { id, second }) => {
      const path = `reports/${id}/${client.uid('B')}`;
      return [
        refusal('a second report of the same item', second),
        refusal('the old report deleted', await share(client, 'B', { [path]: null })),
        refusal('the old report changed without a new time', await share(client, 'B', { [`${path}/reason`]: 'offensive' })),
      ];
    },
    control: async (client, { id }) => [acceptance('one report of the new item', await report(client, 'B', id))],
  },
];
