// The accepted terms for students' data, before the first push (#476). Who may write them: `identity` and `deletion`.
import { acceptance, refusal } from '../runner.mjs';
import { NOW, acceptedTerms, batch, push, rowKey, seedTerms, upsert, userPath } from '../sync.mjs';

const termsPath = (client, role) => `${userPath(client, role)}/meta/terms`;

const firstPush = (client, role) => batch(client, role, [upsert(rowKey('classes'))]);

const withoutTerms = ({ 'meta/terms': terms, ...body }) => body;

export const studentTerms = [
  {
    group: 'studentTerms',
    name: 'an acceptance holds a version and the server time only',
    real: null,
    refused: async (client) => {
      const faults = [
        ['no version', { at: NOW }],
        ['no time', { v: 1 }],
        ['a version that is text', { v: '1', at: NOW }],
        ['version 0', { v: 0, at: NOW }],
        ['version 1.5', { v: 1.5, at: NOW }],
        ['a time of the client', { v: 1, at: Date.now() }],
        ['an unknown field', { v: 1, at: NOW, name: 'x' }],
        ['the version alone', 1],
      ];
      const results = [];
      for (const [what, terms] of faults) results.push(refusal(what, await push(client, 'A', { 'meta/terms': terms })));
      return results;
    },
    control: async (client) => {
      const response = await push(client, 'A', acceptedTerms());
      const stored = await client.peek(termsPath(client, 'A'));
      return [
        acceptance('version 1', response, { holds: stored?.v === 1 && Math.abs(Date.now() - stored.at) < 60_000 }),
        acceptance('a first version above 1', await push(client, 'B', acceptedTerms(7))),
      ];
    },
  },
  {
    group: 'studentTerms',
    name: 'an accepted version only rises and cannot be removed',
    real: null,
    arrange: (client) => seedTerms(client, 'A', { v: 2, at: 5 }),
    refused: async (client) => {
      const attempts = [
        ['the same version again', acceptedTerms(2)],
        ['a lower version', acceptedTerms(1)],
        ['a new time alone', { 'meta/terms/at': NOW }],
        ['a higher version with the old time', { 'meta/terms/v': 3 }],
        ['removed', { 'meta/terms': null }],
        ['the version removed', { 'meta/terms/v': null, 'meta/terms/at': NOW }],
      ];
      const results = [];
      for (const [what, body] of attempts) {
        const response = await push(client, 'A', body);
        const stored = await client.peek(termsPath(client, 'A'));
        results.push(refusal(what, response, { intact: stored?.v === 2 && stored.at === 5 }));
      }
      return results;
    },
    control: async (client) => {
      const response = await push(client, 'A', acceptedTerms(3));
      return [acceptance('a higher version', response, { holds: (await client.peek(`${termsPath(client, 'A')}/v`)) === 3 })];
    },
  },
  {
    group: 'studentTerms',
    // The app asks before. This also holds for a build that does not, because every first push writes the epoch.
    name: 'nothing is uploaded for the first time without the acceptance',
    real: null,
    refused: async (client) => [
      refusal('the epoch alone', await push(client, 'A', { 'meta/epoch': 1 })),
      refusal('a first push', await push(client, 'A', withoutTerms(await firstPush(client, 'A'))), {
        intact: (await client.peek(userPath(client, 'A'))) === null,
      }),
    ],
    control: async (client) => {
      const inOneRequest = await push(client, 'B', await firstPush(client, 'B'));
      const before = await push(client, 'A', acceptedTerms());
      await seedTerms(client, 'C');
      return [
        acceptance('accepted in the same request', inOneRequest),
        acceptance('accepted before', before),
        acceptance('the first push after it', await push(client, 'A', withoutTerms(await firstPush(client, 'A')))),
        acceptance('the epoch alone after it', await push(client, 'C', { 'meta/epoch': 1 })),
      ];
    },
  },
  {
    group: 'studentTerms',
    name: 'an account that syncs already goes on without an acceptance',
    real: null,
    arrange: (client) => client.seed(`${userPath(client, 'A')}/meta`, { epoch: 1 }),
    refused: async (client) => [refusal('the epoch again', await push(client, 'A', { 'meta/epoch': 1, ...acceptedTerms() }))],
    control: async (client) => [acceptance('a push', await push(client, 'A', await firstPush(client, 'A')))],
  },
];
