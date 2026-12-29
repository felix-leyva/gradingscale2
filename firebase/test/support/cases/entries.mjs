// A search, pending or "my items" entry says the same as its item (sharing.md 4).
import { acceptance, refusal } from '../runner.mjs';
import { FULL_META, allowPublish, newShareId, publication, share } from '../sharing.mjs';

/** Publishes an item with every optional field, one of its entries changed by `change`. */
const publishWith = async (client, { options, path }, change) => {
  await allowPublish(client, 'A');
  const id = newShareId();
  const body = await publication(client, 'A', { id, meta: FULL_META, ...options });
  const name = path(id, client.uid('A'));
  return share(client, 'A', { ...body, [name]: { ...body[name], ...change } }, options.anonymous ? 'anonymous' : 'signed');
};

const send = async (client, attempts, result) => {
  const results = [];
  for (const [what, where, change] of attempts) results.push(result(what, await publishWith(client, where, change)));
  return results;
};

const sameAsItem = (name, refused, accepted) => ({
  group: 'entries',
  name,
  real: null,
  refused: (client) => send(client, refused, refusal),
  control: (client) => send(client, accepted, acceptance),
});

/** The same entry of an item without the optional fields. */
const bare = (where) => ({ ...where, options: { ...where.options, meta: {} } });

const listFaults = (where) => [
  ['another name', where, { name: 'Other' }],
  ['another country', where, { country: 'AT' }],
  ['another createdAt', where, { createdAt: 1 }],
  ['another city', where, { city: 'Bonn' }],
  ['no city, though the item has one', where, { city: undefined }],
  ['a city the item does not have', bare(where), { city: 'Berlin' }],
  ['a city that is an object, the item has none', bare(where), { city: { any: 'x' } }],
];

const searchFaults = (rubric, scale) => [
  ...listFaults(rubric),
  ['another sharer code', rubric, { by: newShareId() }],
  ['another subject', rubric, { subject: 'Art' }],
  ['no subject, though the item has one', rubric, { subject: undefined }],
  ['a subject the item does not have', bare(rubric), { subject: 'History' }],
  ['a subject that is an object, the item has none', bare(rubric), { subject: { any: 'x' } }],
  ['the grades of a rubric as its count', rubric, { count: FULL_META.gradeCount }],
  ['the criteria of a grade scale as its count', scale, { count: FULL_META.criteriaCount }],
  ['a count the item does not have', bare(rubric), { count: 4 }],
  ['a count that is an object, the item has none', bare(rubric), { count: { any: 'x' } }],
  ['another levelCount', rubric, { levelCount: 9 }],
  ['a levelCount that is an object, the item has none', bare(rubric), { levelCount: { any: 'x' } }],
];

const searchControls = (rubric, scale) => [
  ['the same as the rubric', rubric, {}],
  ['the same as the grade scale', scale, {}],
  ['an item without the optional fields', bare(rubric), {}],
  ['the counts left out', rubric, { count: undefined, levelCount: undefined }],
];

const indexed = (type) => ({ options: { type }, path: (id) => `index/${type}/${id}` });
const queued = (type) => ({ options: { type, anonymous: true }, path: (id) => `pending/${id}` });
const mine = { options: {}, path: (id, uid) => `byOwner/${uid}/${id}` };

export const entries = [
  sameAsItem('a search entry equals its item',
    searchFaults(indexed('rubrics'), indexed('gradeScales')),
    searchControls(indexed('rubrics'), indexed('gradeScales'))),
  sameAsItem('a pending entry equals its item',
    [...searchFaults(queued('rubrics'), queued('gradeScales')), ['a type that is an object', queued('rubrics'), { type: { any: 'x' } }]],
    searchControls(queued('rubrics'), queued('gradeScales'))),
  sameAsItem('a "my items" entry equals its item',
    [...listFaults(mine), ['another type', mine, { type: 'gradeScales' }]],
    [['the same as the item', mine, {}], ['an item without the optional fields', bare(mine), {}]]),
];
