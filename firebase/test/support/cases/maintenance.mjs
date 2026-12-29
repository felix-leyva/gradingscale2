import { acceptance, refusal } from '../runner.mjs';
import { userPath } from '../sync.mjs';

const RECORD = '/maintenance/restore';
const NOTE = '/maintenance/restored';
const record = { uid: 'x', pushEnabledBefore: 'true', phase: 'writing' };
const note = { fileHash: 'f', epoch: 3, at: 5 };

/** Why: the restore script trusts the record when it switches writes on again and when it removes an account, and the note when it refuses a second restore. */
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
  {
    group: 'maintenance',
    name: 'no client reads or changes the note of its own finished restore',
    real: null,
    arrange: (client) => client.seed(NOTE, { [client.uid('A')]: note }),
    refused: async (client) => {
      const own = { token: client.token('A') };
      const path = `${NOTE}/${client.uid('A')}`;
      const attempts = [];
      for (const [fault, method, at, body] of [
        ['read the note', 'GET', path],
        ['read all notes', 'GET', NOTE],
        ['remove it', 'DELETE', path],
        ['replace it', 'PUT', path, { ...note, fileHash: 'g' }],
        ['create another', 'PUT', `${NOTE}/${client.uid('B')}`, note],
      ]) {
        const answer = await client.send(method, at, { ...own, ...(body === undefined ? {} : { body }) });
        const after = await client.peek(NOTE);
        attempts.push(refusal(fault, answer, { intact: JSON.stringify(after) === JSON.stringify({ [client.uid('A')]: { at: note.at, epoch: note.epoch, fileHash: note.fileHash } }) }));
      }
      return attempts;
    },
    control: async (client) => [acceptance('own account', await client.send('GET', userPath(client, 'A'), { token: client.token('A') }))],
  },
];
