// The limits of sharing.md 4, at their boundaries.
import { acceptance, refusal } from '../runner.mjs';
import { SHARED, allowPublish, publication, published, share } from '../sharing.mjs';
import { NOW } from '../sync.mjs';

const tryPublish = async (client, options) => {
  await allowPublish(client, 'A');
  return share(client, 'A', publication(client, 'A', { searchable: false, mine: false, ...options }));
};

const boundary = (name, accepted, refused) => ({
  group: 'limits',
  name,
  real: null,
  refused: async (client) => {
    const results = [];
    for (const [fault, options] of refused) results.push(refusal(fault, await tryPublish(client, options)));
    return results;
  },
  control: async (client) => {
    const results = [];
    for (const [what, options] of accepted) results.push(acceptance(what, await tryPublish(client, options)));
    return results;
  },
});

const report = (client, id, role, length) =>
  client.send('PUT', `${SHARED}/reports/${id}/${client.uid(role)}`, {
    token: client.token(role),
    body: { reason: 'r'.repeat(length), at: NOW },
  });

const rateAged = async (client, seconds) => {
  await client.seed(`${SHARED}/rate/${client.uid('A')}`, { at: Date.now() - seconds * 1000, id: 'earlier' });
  return share(client, 'A', publication(client, 'A'));
};

export const limits = [
  {
    group: 'limits',
    name: 'one item per 30 s and user',
    real: null,
    refused: async (client) => [refusal('20 s after the last', await rateAged(client, 20))],
    control: async (client) => [acceptance('31 s after the last', await rateAged(client, 31))],
  },
  boundary('payload of at most 200000 characters',
    [['200000', { payload: 'p'.repeat(200000) }]],
    [['200001', { payload: 'p'.repeat(200001) }]]),
  boundary('name of at most 120 characters',
    [['120', { name: 'n'.repeat(120) }]],
    [['121', { name: 'n'.repeat(121) }]]),
  boundary('city of at most 80 characters',
    [['80', { city: 'c'.repeat(80) }]],
    [['81', { city: 'c'.repeat(81) }]]),
  boundary('country as two capital letters',
    [['DE', { country: 'DE' }]],
    [['de', { country: 'de' }], ['DEU', { country: 'DEU' }]]),
  {
    group: 'limits',
    name: 'report reason of at most 500 characters',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => [refusal('501', await report(client, id, 'B', 501))],
    control: async (client, { id }) => [acceptance('500', await report(client, id, 'B', 500))],
  },
];
