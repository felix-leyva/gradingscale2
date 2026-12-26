// The two queries the app sends. Without `.indexOn` the server answers them with 400.
import { acceptance, refusal } from '../runner.mjs';
import { SHARED, published } from '../sharing.mjs';
import { pushed, rowKey, upsert, userPath } from '../sync.mjs';

const query = (client, role, path, params) => client.send('GET', path, { token: client.token(role), query: params });

export const queries = [
  {
    group: 'queries',
    name: 'the pull asks for rows by updatedAt',
    real: null,
    arrange: async (client) => {
      const key = rowKey('classes');
      await pushed(client, 'A', [upsert(key)]);
      return { key, rows: `${userPath(client, 'A')}/rows`, params: { orderBy: '"updatedAt"', startAt: '0' } };
    },
    refused: async (client, { rows, params }) => [refusal('by another user', await query(client, 'B', rows, params))],
    control: async (client, { key, rows, params }) => {
      const response = await query(client, 'A', rows, params);
      return [acceptance('by its user', response, { holds: response.body?.[key] !== undefined })];
    },
  },
  {
    group: 'queries',
    name: 'the search asks for entries by country',
    real: null,
    arrange: async (client) => ({
      id: await published(client, 'A'),
      path: `${SHARED}/index/rubrics`,
      params: { orderBy: '"country"', equalTo: '"DE"' },
    }),
    refused: async (client, { path, params }) => [refusal('signed out', await client.send('GET', path, { query: params }))],
    control: async (client, { id, path, params }) => {
      const response = await query(client, 'B', path, params);
      return [acceptance('by any user', response, { holds: response.body?.[id] !== undefined })];
    },
  },
];
