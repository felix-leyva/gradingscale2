// The example rubrics (#350), the file which the owner uploads: every session reads them, only the admin writes them.
import { readFileSync } from 'node:fs';
import { acceptance, refusal } from '../runner.mjs';

const NODE = '/exampleRubrics/v1';
const examples = JSON.parse(readFileSync(new URL('../../../catalogue/exampleRubrics.v1.json', import.meta.url), 'utf8'));
const SIGNED_IN = ['anonymous', 'signed', 'unconfirmed'];
const PATHS = [`${NODE}/en`, `${NODE}/es/teamwork`, NODE];

const seeded = (client) => client.seed(NODE, examples);

const get = (client, path, session) => client.send('GET', path, { token: session && client.token('A', session) });

const reads = async (client, path, session) => {
  const response = await get(client, path, session);
  return acceptance(`${session} reads ${path}`, response, { holds: response.body !== null });
};

const mine = { ...examples.en.teamwork, name: 'Mine' };
const writes = [
  ['PUT on an example', 'PUT', `${NODE}/en/teamwork`, mine],
  ['a new example', 'PUT', `${NODE}/en/mine`, mine],
  ['PATCH of a language', 'PATCH', `${NODE}/en`, { mine }],
  ['DELETE of a language', 'DELETE', `${NODE}/en`, undefined],
  ['DELETE of all', 'DELETE', '/exampleRubrics', undefined],
];

const snapshot = async (client) => JSON.stringify(await client.peek('/exampleRubrics'));

async function refusedWrites(client) {
  const before = await snapshot(client);
  const refused = [];
  for (const session of ['anonymous', 'signed']) {
    for (const [fault, method, path, body] of writes) {
      const response = await client.send(method, path, { token: client.token('A', session), body });
      refused.push(refusal(`${session}: ${fault}`, response, { intact: (await snapshot(client)) === before }));
    }
  }
  return refused;
}

export const exampleRubrics = [
  {
    group: 'exampleRubrics',
    name: 'every session reads the examples, signed out does not',
    real: null,
    arrange: seeded,
    refused: async (client) =>
      Promise.all(PATHS.map(async (path) => refusal(`signed out reads ${path}`, await get(client, path)))),
    control: async (client) =>
      Promise.all(SIGNED_IN.flatMap((session) => PATHS.map((path) => reads(client, path, session)))),
  },
  {
    group: 'exampleRubrics',
    name: 'no client writes the examples',
    real: null,
    arrange: seeded,
    refused: refusedWrites,
    control: async (client) => Promise.all(['anonymous', 'signed'].map((session) => reads(client, NODE, session))),
  },
  {
    group: 'exampleRubrics',
    name: 'a neighbour node stays closed',
    real: null,
    arrange: async (client) => {
      await seeded(client);
      await client.seed('/exampleRubricsOther', { a: 1 });
    },
    refused: async (client) =>
      Promise.all(
        ['anonymous', 'signed'].map(async (session) =>
          refusal(`${session} reads the neighbour`, await get(client, '/exampleRubricsOther', session)),
        ),
      ),
    control: async (client) => Promise.all(['anonymous', 'signed'].map((session) => reads(client, NODE, session))),
  },
];
