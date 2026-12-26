// Key encoding (architecture 6.2) and the batch limit (6.5).
import { acceptance, refusal } from '../runner.mjs';
import { batch, newId, push, rowKey, upsert, userPath } from '../sync.mjs';

const write = async (client, rows) => push(client, 'A', await batch(client, 'A', rows));

const many = (count) => {
  const prefix = newId('bulk');
  return Array.from({ length: count }, (_, i) => `students~${prefix}-${i}`);
};

export const keys = [
  {
    group: 'keys',
    name: 'encoded keys are accepted and numeric keys come back as an array',
    real: 'adapted',
    arrange: async () => ({ key: rowKey('classMembers', `${newId('a')}!2F!7E!21`, '!') }),
    refused: async (client) => [
      refusal('an unencoded dot', await write(client, [upsert(`classes~${newId('a')}.1`)]), { expected: 400 }),
    ],
    control: async (client, { key }) => {
      const response = await write(client, [upsert(key, { extra: { 'v/list/0': 'a', 'v/list/1': 'b', 'v/list/2': 'c' } })]);
      const row = await client.send('GET', `${userPath(client, 'A')}/rows/${key}`, { token: client.token('A') });
      return [acceptance('~ and ! in the key, numeric keys as array', response, { holds: Array.isArray(row.body?.v?.list) })];
    },
  },
  {
    group: 'keys',
    name: '500 rows go in one batch',
    real: 'adapted',
    arrange: async () => ({ rows: many(500) }),
    refused: async (client, { rows }) => {
      const bad = rows.map((key, i) => upsert(key, { rev: i === 499 ? 2 : 1 }));
      const response = await write(client, bad);
      const intact = (await client.peek(`${userPath(client, 'A')}/rows/${rows[0]}`)) === null;
      return [refusal('one of 500 rows wrong', response, { intact })];
    },
    control: async (client, { rows }) => {
      const response = await write(client, rows.map((key) => upsert(key)));
      const holds = (await client.peek(`${userPath(client, 'A')}/rows/${rows[499]}`)) !== null;
      return [acceptance('500 rows', response, { holds })];
    },
  },
];
