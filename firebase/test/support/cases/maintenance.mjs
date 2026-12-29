import { acceptance, refusal } from '../runner.mjs';
import { userPath } from '../sync.mjs';

const RECORD = '/maintenance/restore';
const record = { uid: 'x', pushEnabledBefore: 'true', phase: 'writing' };

/** Why: the restore script trusts this record when it switches writes on again and when it removes an account. */
export const maintenance = [
  {
    group: 'maintenance',
    name: 'no client reads or changes the record of a restore',
    real: null,
    arrange: (client) => client.seed(RECORD, { ...record, uid: client.uid('A') }),
    refused: async (client) => {
      const own = { token: client.token('A') };
      const before = await client.peek(RECORD);
      const attempts = [];
      const attempt = async (fault, method, path, body) => {
        const { status, body: answer } = await client.send(method, path, { ...own, ...(body === undefined ? {} : { body }) });
        const after = await client.peek(RECORD);
        attempts.push(refusal(fault, { status, body: answer }, { intact: JSON.stringify(after) === JSON.stringify(before) }));
      };
      await attempt('read the record', 'GET', RECORD);
      await attempt('read the parent', 'GET', '/maintenance');
      await attempt('remove it', 'DELETE', RECORD);
      await attempt('replace it', 'PUT', RECORD, record);
      await attempt('change its phase', 'PUT', `${RECORD}/phase`, 'released');
      await attempt('write beside it', 'PUT', '/maintenance/other', true);
      await client.seed(RECORD, null);
      const created = await client.send('PUT', RECORD, { ...own, body: record });
      attempts.push(refusal('create it', created, { intact: (await client.peek(RECORD)) === null }));
      return attempts;
    },
    // Nothing of a client is accepted there: the control is the same session on a path which is its own.
    control: async (client) => [acceptance('own account', await client.send('GET', userPath(client, 'A'), { token: client.token('A') }))],
  },
];
