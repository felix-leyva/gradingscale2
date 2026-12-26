// The field rules of a shared item and its entries, one fault at a time.
import { acceptance, refusal } from '../runner.mjs';
import { SHARED, allowPublish, publication, published, share } from '../sharing.mjs';
import { NOW, newId } from '../sync.mjs';

const without = (body, path) => Object.fromEntries(Object.entries(body).filter(([name]) => name !== path));

/** A publish of a new item whose body `change` damages; the undamaged twin is the control. */
const damaged = (name, faults, options = {}, sender = 'signed') => ({
  group: 'shape',
  name,
  real: null,
  refused: async (client) => {
    const results = [];
    for (const [fault, change] of faults) {
      await allowPublish(client, 'A');
      const id = newId('share');
      const body = change(publication(client, 'A', { id, ...options }), id, client.uid('A'));
      results.push(refusal(fault, await share(client, 'A', body, sender)));
    }
    return results;
  },
  control: async (client) => {
    await allowPublish(client, 'A');
    return [acceptance('undamaged', await share(client, 'A', publication(client, 'A', options), sender))];
  },
});

const item = (change) => (body, id) => ({ ...body, [`items/${id}`]: change(body[`items/${id}`]) });

const entry = (path, change) => (body, id, uid) => {
  const name = path(id, uid);
  return { ...body, [name]: change(body[name]) };
};

const searchEntry = (change) => entry((id) => `index/rubrics/${id}`, change);
const pendingEntry = (change) => entry((id) => `pending/${id}`, change);
const myEntry = (change) => entry((id, uid) => `byOwner/${uid}/${id}`, change);

const omit = (key) => (value) => without(value, key);
const set = (change) => (value) => ({ ...value, ...change });

const entryFaults = (where) => [
  ['no country', where(omit('country'))],
  ['no name', where(omit('name'))],
  ['no createdAt', where(omit('createdAt'))],
  ['a name that is a number', where(set({ name: 1 }))],
  ['a name of 121 characters', where(set({ name: 'n'.repeat(121) }))],
  ['a city of 121 characters', where(set({ city: 'c'.repeat(121) }))],
  ['an unknown field', where(set({ extra: 'x' }))],
];

export const shape = [
  damaged('an item is complete and well formed', [
    ['no v', item(omit('v'))],
    ['no listed', item(omit('listed'))],
    ['a createdAt of the client', item(set({ createdAt: 1 }))],
    ['an unknown type', item(set({ type: 'other' }))],
    ['a payload that is not text', item(set({ payload: 1 }))],
    ['a name that is not text', item(set({ meta: { country: 'DE', name: 1 } }))],
    ['no country', item(set({ meta: { name: 'Essay' } }))],
  ], { searchable: false }),
  damaged('an item needs its rate and owner entries', [
    ['no rate entry', (body, id, uid) => without(body, `rate/${uid}`)],
    ['no owner entry', (body, id) => without(body, `owners/${id}`)],
    ['the owner is someone else', (body, id) => ({ ...body, [`owners/${id}`]: 'someone-else' })],
    ['the rate entry names another item', (body, id, uid) => ({ ...body, [`rate/${uid}`]: { at: NOW, id: 'other' } })],
    ['a rate id that is a number', (body, id, uid) => ({ ...body, [`rate/${uid}`]: { at: NOW, id: 1 } })],
  ], { searchable: false, mine: false }),
  damaged('a search entry is complete and short', [
    ...entryFaults(searchEntry),
    ['a lower-case country', searchEntry(set({ country: 'de' }))],
    ['under the other type', (body, id) => ({ ...without(body, `index/rubrics/${id}`), [`index/gradeScales/${id}`]: body[`index/rubrics/${id}`] })],
  ]),
  damaged('a pending entry is complete and short', [
    ...entryFaults(pendingEntry),
    ['no type', pendingEntry(omit('type'))],
    ['the other type', pendingEntry(set({ type: 'gradeScales' }))],
  ], { anonymous: true }, 'anonymous'),
  damaged('a "my items" entry has a type and a short name', [
    ['no type', myEntry(omit('type'))],
    ['no name', myEntry(omit('name'))],
    ['a name of 121 characters', myEntry(set({ name: 'n'.repeat(121) }))],
  ]),
  {
    group: 'shape',
    name: 'a report reason is text',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => [
      refusal('a number', await client.send('PUT', `${SHARED}/reports/${id}/${client.uid('B')}`, { token: client.token('B'), body: { reason: 1 } })),
    ],
    control: async (client, { id }) => [
      acceptance('text', await client.send('PUT', `${SHARED}/reports/${id}/${client.uid('B')}`, { token: client.token('B'), body: { reason: '1' } })),
    ],
  },
];
