// The field rules of a shared item and its entries, one fault at a time.
import { acceptance, refusal } from '../runner.mjs';
import { FULL_META, SHARED, allowPublish, codeOf, newShareId, publication, published, removal, report, reportPerson, share } from '../sharing.mjs';
import { NOW } from '../sync.mjs';

const without = (body, path) => Object.fromEntries(Object.entries(body).filter(([name]) => name !== path));

/** A publish of a new item whose body each entry of `faults` damages; `controls` change it in allowed ways. */
const damaged = (name, faults, options = {}, controls = [['undamaged', (body) => body]]) => {
  const send = async (client, changes, result) => {
    const results = [];
    for (const [what, change] of changes) {
      await allowPublish(client, 'A');
      const id = newShareId();
      const body = change(await publication(client, 'A', { id, ...options }), id, client.uid('A'));
      results.push(result(what, await share(client, 'A', body, options.anonymous ? 'anonymous' : 'signed')));
    }
    return results;
  };
  return {
    group: 'shape',
    name,
    real: null,
    refused: (client) => send(client, faults, refusal),
    control: (client) => send(client, controls, acceptance),
  };
};

const entry = (path, change) => (body, id, uid) => {
  const name = path(id, uid);
  return { ...body, [name]: change(body[name]) };
};

const item = (change) => entry((id) => `items/${id}`, change);
const searchEntry = (change) => entry((id) => `index/rubrics/${id}`, change);
const pendingEntry = (change) => entry((id) => `pending/${id}`, change);
const myEntry = (change) => entry((id, uid) => `byOwner/${uid}/${id}`, change);
const rateEntry = (change) => entry((id, uid) => `rate/${uid}`, change);

const omit = (key) => (value) => without(value, key);
const set = (change) => (value) => ({ ...value, ...change });
const meta = (change) => item((value) => ({ ...value, meta: { ...value.meta, ...change } }));

const withoutMeta = (key) => item((value) => ({ ...value, meta: omit(key)(value.meta) }));

const searchKeys = ['nameKey', 'cityKey', 'subjectKey'];

const entryFaults = (where) => [
  ['no country', where(omit('country'))],
  ['no name', where(omit('name'))],
  ['no createdAt', where(omit('createdAt'))],
  ['no sharer code', where(omit('by'))],
  ['a name that is a number', where(set({ name: 1 }))],
  ['a name of 121 characters', where(set({ name: 'n'.repeat(121) }))],
  ['a city of 121 characters', where(set({ city: 'c'.repeat(121) }))],
  ...searchKeys.map((key) => [`a ${key} of 121 characters`, where(set({ [key]: 'k'.repeat(121) }))]),
  ['a count as text', where(set({ count: '4' }))],
  ['a levelCount as text', where(set({ levelCount: '5' }))],
  ['an unknown field', where(set({ extra: 'x' }))],
];

const entryControls = (where) => [
  ['undamaged', (body) => body],
  ['search keys of 120 characters', where(set(Object.fromEntries(searchKeys.map((key) => [key, 'k'.repeat(120)]))))],
];

const alone = { searchable: false, mine: false };

const isObject = (value) => typeof value === 'object' && !('.sv' in value);
const withPriority = (value) => (isObject(value) ? { ...value, '.priority': 1 } : { '.value': value, '.priority': 1 });

/** `value` once for itself and once for every field below it, each time with a priority on that node only. */
const priorities = (value, path) => [
  [path, withPriority(value)],
  ...(isObject(value) ? Object.entries(value) : []).flatMap(([key, child]) =>
    priorities(child, `${path}/${key}`).map(([where, changed]) => [where, { ...value, [key]: changed }])),
];

/** A publish with every field the rules name. */
const everyField = async (client, role, options = {}) => {
  const id = newShareId();
  const body = await publication(client, role, { id, meta: FULL_META, ...options });
  const keys = { nameKey: 'essay', cityKey: 'berlin', subjectKey: 'history' };
  const search = Object.keys(body).find((path) => /^(index|pending)\//.test(path));
  return { ...body, [search]: { ...body[search], ...keys } };
};

export const shape = [
  damaged('an item is complete and well formed', [
    ['no v', item(omit('v'))],
    ['no listed', item(omit('listed'))],
    ['a createdAt of the client', item(set({ createdAt: 1 }))],
    ['an unknown type', item(set({ type: 'other' }))],
    ['a payload that is not text', item(set({ payload: 1 }))],
    ['a name that is not text', meta({ name: 1 })],
    ['no country', withoutMeta('country')],
    ['no name', withoutMeta('name')],
    ['no sharer code', withoutMeta('by')],
    ['a sharer code that is a number', meta({ by: 1 })],
  ], alone),
  damaged('an item holds named fields only', [
    ['an unknown field', item(set({ extra: 'x' }))],
    ['an unknown field in meta', meta({ extra: 'x' })],
    ['curated', item(set({ curated: true }))],
    ['listed as text', item(set({ listed: 'true' }))],
    ['v as text', item(set({ v: '1' }))],
    ['v 0', item(set({ v: 0 }))],
    ['v 1.5', item(set({ v: 1.5 }))],
  ], alone, [
    ['undamaged', (body) => body],
    ['every optional field', meta(FULL_META)],
    ['v 2', item(set({ v: 2 }))],
  ]),
  {
    group: 'shape',
    name: 'a share id is 22 characters of base64url',
    real: null,
    refused: async (client) => {
      const results = [];
      for (const [fault, id] of [
        ['21 characters', newShareId().slice(1)],
        ['23 characters', `${newShareId()}x`],
        ['a character outside base64url', `${newShareId().slice(1)}!`],
      ]) {
        await allowPublish(client, 'A');
        results.push(refusal(fault, await share(client, 'A', await publication(client, 'A', { id, ...alone }))));
      }
      return results;
    },
    control: async (client) => {
      await allowPublish(client, 'A');
      const id = `${newShareId().slice(2)}-_`;
      return [acceptance('22 with - and _', await share(client, 'A', await publication(client, 'A', { id, ...alone })))];
    },
  },
  damaged('an item needs its rate and owner entries', [
    ['no rate entry', (body, id, uid) => without(body, `rate/${uid}`)],
    ['no owner entry', (body, id) => without(body, `owners/${id}`)],
    ['the owner is someone else', (body, id) => ({ ...body, [`owners/${id}`]: 'someone-else' })],
    ['the rate entry names another item', rateEntry(set({ id: 'other' }))],
    ['a rate id that is a number', rateEntry(set({ id: 1 }))],
  ], alone),
  damaged('a search entry is complete and short', [
    ...entryFaults(searchEntry),
    ['a lower-case country', searchEntry(set({ country: 'de' }))],
    ['under the other type', (body, id) => ({ ...without(body, `index/rubrics/${id}`), [`index/gradeScales/${id}`]: body[`index/rubrics/${id}`] })],
  ], {}, entryControls(searchEntry)),
  damaged('a pending entry is complete and short', [
    ...entryFaults(pendingEntry),
    ['no type', pendingEntry(omit('type'))],
    ['the other type', pendingEntry(set({ type: 'gradeScales' }))],
  ], { anonymous: true }, entryControls(pendingEntry)),
  damaged('a "my items" entry is complete and holds named fields only', [
    ['no type', myEntry(omit('type'))],
    ['no name', myEntry(omit('name'))],
    ['no country', myEntry(omit('country'))],
    ['no createdAt', myEntry(omit('createdAt'))],
    ['a name of 121 characters', myEntry(set({ name: 'n'.repeat(121) }))],
    ['an unknown field', myEntry(set({ extra: 'x' }))],
    ['a sharer code', (body, id, uid) => myEntry(set({ by: body[`items/${id}`].meta.by }))(body, id, uid)],
  ]),
  {
    group: 'shape',
    name: 'a rate entry holds a time and a share id only',
    real: null,
    refused: async (client) => {
      const results = [];
      for (const [fault, body] of [
        ['no at', { id: 'x' }],
        ['no id', { at: NOW }],
        ['an id of 23 characters', { at: NOW, id: 'x'.repeat(23) }],
        ['an unknown field', { at: NOW, id: 'x', extra: 'x' }],
      ]) results.push(refusal(fault, await share(client, 'A', { [`rate/${client.uid('A')}`]: body })));
      return results;
    },
    control: async (client) => [
      acceptance('an id of 22 characters', await share(client, 'A', { [`rate/${client.uid('A')}`]: { at: NOW, id: 'x'.repeat(22) } })),
    ],
  },
  {
    group: 'shape',
    name: 'a report holds a reason as text and the server time only',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => {
      const results = [];
      for (const [fault, body] of [
        ['a reason that is a number', { reason: 1, at: NOW }],
        ['no reason', { at: NOW }],
        ['no at', { reason: '1' }],
        ['an at of the client', { reason: '1', at: 1 }],
        ['an unknown field', { reason: '1', at: NOW, extra: 'x' }],
      ]) results.push(refusal(fault, await report(client, 'B', id, body)));
      return results;
    },
    control: async (client, { id }) => [acceptance('text', await report(client, 'B', id, { reason: '1', at: NOW }))],
  },
  {
    group: 'shape',
    name: 'a report needs an item',
    real: null,
    arrange: async (client) => {
      const removed = await published(client, 'A');
      await share(client, 'A', removal(client.uid('A'), removed));
      return { removed, id: await published(client, 'A') };
    },
    refused: async (client, { removed }) => {
      await allowPublish(client, 'A');
      const id = newShareId();
      const together = { ...(await publication(client, 'A', { id })), [`reports/${id}/${client.uid('A')}`]: { reason: 'person', at: NOW } };
      return [
        refusal('an unknown id', await report(client, 'B', newShareId())),
        refusal('created together with its item', await share(client, 'A', together)),
        refusal('an item that was removed', await report(client, 'B', removed)),
      ];
    },
    control: async (client, { id }) => [acceptance('an existing item', await report(client, 'B', id))],
  },
  {
    group: 'shape',
    // A priority is stored beside a value, in any size, and `$other` does not see it.
    name: 'no node takes a priority',
    real: null,
    arrange: async (client) => {
      const id = await published(client, 'B');
      // A user of its own for each, so that both bodies claim a code.
      const bodies = {
        signed: { role: 'A', body: await everyField(client, 'A') },
        anonymous: { role: 'D', body: await everyField(client, 'D', { anonymous: true }) },
      };
      return { id, bodies };
    },
    refused: async (client, { id, bodies }) => {
      const results = [];
      for (const [provider, { role, body }] of Object.entries(bodies)) {
        for (const [path, value] of Object.entries(body)) {
          for (const [node, changed] of priorities(value, path.split('/')[0])) {
            results.push(refusal(`${provider}: on ${node}`, await share(client, role, { ...body, [path]: changed }, provider)));
          }
        }
      }
      for (const [node, changed] of priorities({ reason: 'person', at: NOW }, 'reports')) {
        results.push(refusal(`on ${node}`, await report(client, 'C', id, changed)));
      }
      const { by } = await client.peek(`${SHARED}/items/${id}/meta`);
      for (const [node, changed] of priorities({ by, reason: 'person', at: NOW }, 'personReports')) {
        results.push(refusal(`on ${node}`, await reportPerson(client, 'C', id, changed)));
      }
      return results;
    },
    control: async (client, { id, bodies }) => {
      const results = [];
      for (const [provider, { role, body }] of Object.entries(bodies)) {
        results.push(acceptance(`${provider}: the same publish without it`, await share(client, role, body, provider)));
      }
      return [
        ...results,
        acceptance('the same report without it', await report(client, 'C', id)),
        acceptance('the same report of the person without it', await reportPerson(client, 'C', id, { by: codeOf(client, 'B') })),
      ];
    },
  },
];
