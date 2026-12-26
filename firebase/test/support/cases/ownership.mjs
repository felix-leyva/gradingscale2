import { acceptance, refusal } from '../runner.mjs';
import { SHARED, allowPublish, publication, published, removal, share } from '../sharing.mjs';
import { newId } from '../sync.mjs';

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
      const handOver = await share(client, 'A', {
        [`owners/${id}`]: client.uid('B'),
        [`byOwner/${client.uid('A')}/${id}`]: null,
        [`byOwner/${client.uid('B')}/${id}`]: { type: 'rubrics', name: 'Essay' },
      });
      return { id, handOver };
    },
    refused: async (client, { id }) => [
      refusal('delete by the old owner', await share(client, 'A', removal(client.uid('A'), id))),
      refusal('the item taken back', await share(client, 'A', { [`owners/${id}`]: client.uid('A') })),
    ],
    control: async (client, { id, handOver }) => [
      acceptance('the hand-over', handOver),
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
    // Stop sharing with one entry left out: everything else goes in the same request.
    refused: async (client, { rubric, scale, queued }) => {
      const attempts = [
        ['the search entry of a rubric stays', rubric, 'rubrics', `index/rubrics/${rubric}`, 'signed'],
        ['the search entry of a grade scale stays', scale, 'gradeScales', `index/gradeScales/${scale}`, 'signed'],
        ['the pending entry stays', queued, 'rubrics', `pending/${queued}`, 'anonymous'],
      ];
      const results = [];
      for (const [fault, id, type, kept, provider] of attempts) {
        const body = removal(client.uid('A'), id, type);
        delete body[kept];
        const response = await share(client, 'A', body, provider);
        results.push(refusal(fault, response, { intact: (await client.peek(`${SHARED}/items/${id}`)) !== null }));
      }
      return results;
    },
    control: async (client, { rubric, scale, queued, unlisted }) => {
      const attempts = [
        ['a signed-in owner stops sharing a rubric', rubric, 'rubrics', 'signed'],
        ['a signed-in owner stops sharing a grade scale', scale, 'gradeScales', 'signed'],
        ['an anonymous owner stops sharing', queued, 'rubrics', 'anonymous'],
      ];
      const results = [];
      for (const [what, id, type, provider] of attempts) {
        const response = await share(client, 'A', removal(client.uid('A'), id, type), provider);
        const left = [];
        for (const path of Object.keys(removal(client.uid('A'), id, type))) left.push(await client.peek(`${SHARED}/${path}`));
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
    arrange: async () => ({ id: newId('share') }),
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
        handOver: { [`owners/${id}`]: client.uid('B'), [`byOwner/${client.uid('A')}/${id}`]: null },
      };
    },
    refused: async (client, { id, handOver }) => [
      refusal('with a delete of the new owner\'s entry', await share(client, 'A', { ...handOver, [`byOwner/${client.uid('B')}/${id}`]: null })),
    ],
    control: async (client, { handOver }) => [acceptance('the hand-over alone', await share(client, 'A', handOver))],
  },
];
