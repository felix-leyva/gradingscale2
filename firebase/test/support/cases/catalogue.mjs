// The public catalogue of grade scales: every session reads it, only the admin writes it.
import { acceptance, refusal } from '../runner.mjs';

const NAME = 'Germany_Berlin JGH Französisch, Spanisch, Russisch';
const scale = (percentage) => ({ country: 'Germany', gradeScaleName: NAME, grades: [{ gradeName: '1', percentage }] });
const stored = { countriesAndGrades: { Germany: ['IHK', 'Berlin JGH Französisch, Spanisch, Russisch'] }, gradeScales: { [NAME]: scale(0.95) } };
const nodes = Object.keys(stored);
const SIGNED_IN = ['anonymous', 'signed', 'unconfirmed'];

const seeded = async (client) => {
  for (const [node, value] of Object.entries(stored)) await client.seed(`/${node}`, value);
};

const get = (client, path, session) => client.send('GET', path, { token: session && client.token('A', session) });

const reads = async (client, path, session) => {
  const response = await get(client, path, session);
  return acceptance(`${session} reads ${path}`, response, { holds: response.body !== null });
};

const writes = [
  ['PUT on a list', 'PUT', '/countriesAndGrades/Germany', ['Mine']],
  ['PUT on a scale', 'PUT', `/gradeScales/${NAME}`, scale(0.1)],
  ['a new scale', 'PUT', '/gradeScales/Germany_Mine', scale(0.1)],
  ['PATCH of the lists', 'PATCH', '/countriesAndGrades', { Mexico: ['SEP'] }],
  ['PATCH of the scales', 'PATCH', '/gradeScales', { Germany_Mine: scale(0.1) }],
  ['DELETE of the lists', 'DELETE', '/countriesAndGrades', undefined],
  ['DELETE of the scales', 'DELETE', '/gradeScales', undefined],
];

/** The server's own text of both nodes: it keeps keys in its own order. */
const snapshot = async (client) => JSON.stringify(await Promise.all(nodes.map((node) => client.peek(`/${node}`))));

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

export const catalogue = [
  {
    group: 'catalogue',
    name: 'every session reads the catalogue, signed out does not',
    real: null,
    arrange: seeded,
    refused: async (client) =>
      Promise.all(
        ['/countriesAndGrades', `/gradeScales/${NAME}`, '/gradeScales'].map(async (path) =>
          refusal(`signed out reads ${path}`, await get(client, path)),
        ),
      ),
    control: async (client) =>
      Promise.all(
        SIGNED_IN.flatMap((session) =>
          ['/countriesAndGrades', `/gradeScales/${NAME}`, '/gradeScales'].map((path) => reads(client, path, session)),
        ),
      ),
  },
  {
    group: 'catalogue',
    name: 'no client writes the catalogue',
    real: null,
    arrange: seeded,
    refused: refusedWrites,
    control: async (client) =>
      Promise.all(['anonymous', 'signed'].flatMap((session) => nodes.map((node) => reads(client, `/${node}`, session)))),
  },
  {
    group: 'catalogue',
    name: 'a neighbour node stays closed',
    real: null,
    arrange: async (client) => {
      await seeded(client);
      await client.seed('/gradeScalesOther', { a: 1 });
    },
    refused: async (client) =>
      Promise.all(
        ['anonymous', 'signed'].flatMap((session) =>
          ['/', '/gradeScalesOther'].map(async (path) => refusal(`${session} reads ${path}`, await get(client, path, session))),
        ),
      ),
    control: async (client) => Promise.all(['anonymous', 'signed'].map((session) => reads(client, '/gradeScales', session))),
  },
];
