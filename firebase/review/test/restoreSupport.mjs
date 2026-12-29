// A teacher's account before a restore, a backup of it, and runs that are stopped at any write.
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, before, beforeEach } from 'node:test';
import { emulatorClient, loadRules } from '../../test/support/emulator.mjs';
import { connect, targetFrom } from '../database.mjs';
import { commands, confirmBoth } from '../restore.mjs';
import { emulator } from './support.mjs';

const folder = new URL('../../../core/domain/src/jvmTest/resources/sync/restore/', import.meta.url);
const read = (name) => JSON.parse(readFileSync(new URL(`${name}.json`, folder), 'utf8'));

/** The same files are the measure for the restore helper of the engine's tests. */
export const fixture = () => ({ current: read('current'), backup: read('backup'), expected: read('expected') });

/** Every name in the fixture: none of them may be printed. */
export const NAMES = /Ada Example|Exam |Oral exam|Class k|Scale s|Level g|Demo phone|Fluency/;

export class Killed extends Error {}

/** `update` reports each write before and after; a hook that throws `Killed` ends all use of the database, like a killed process. */
export function tapped(db, { before: ahead = () => {}, after: behind = () => {} } = {}) {
  let writes = 0;
  let dead = false;
  const alive = async (action) => {
    if (dead) throw new Killed();
    try {
      return await action();
    } catch (error) {
      dead ||= error instanceof Killed;
      throw error;
    }
  };
  const update = (ref) => (values) => alive(async () => {
    const number = (writes += 1);
    await ahead(number, values);
    await ref.update(values);
    await behind(number, values);
  });
  return {
    ref: (path) => {
      const ref = path === undefined ? db.ref() : db.ref(path);
      return { get: () => alive(() => ref.get()), update: update(ref) };
    },
    writes: () => writes,
  };
}

/** A namespace per file; before each test the fixture's account of `context.uid`, and one of another teacher. */
export function restoreGroup(group) {
  const namespace = `demo-gradingscale-restore-${group}`;
  const env = { FIREBASE_DATABASE_EMULATOR_HOST: emulator, RESTORE_DATABASE_URL: `http://${emulator}?ns=${namespace}` };
  const client = emulatorClient(namespace, 'restore');
  const uid = client.uid('A');
  const files = mkdtempSync(join(tmpdir(), 'restore-test-'));
  const context = { namespace, env, client, uid, file: join(files, 'backup.json') };
  let connection;

  context.fileWith = (name, content) => {
    const path = join(files, name);
    writeFileSync(path, content);
    return path;
  };
  context.peek = (path) => client.peek(path);
  context.account = () => client.peek(`/users/${uid}`);
  context.record = () => client.peek('/maintenance/restore');
  context.pushEnabled = () => client.peek('/config/sync/pushEnabled');
  context.setSwitch = (value) => client.seed('/config/sync/pushEnabled', value);
  context.markDeleted = () => client.seed(`/accountState/${uid}/deleting`, 5);
  /** As the app does it: the marker first, then the tree in one request. */
  context.deleteAccount = async () => {
    const token = client.token('A');
    const marker = await client.send('PUT', `/accountState/${uid}`, { token, body: { deleting: { '.sv': 'timestamp' } } });
    const tree = await client.send('DELETE', `/users/${uid}`, { token });
    if (marker.status !== 200 || tree.status !== 200) throw new Error(`Deleting failed: ${marker.status} ${tree.status}`);
  };
  context.reset = async () => {
    const { current } = fixture();
    for (const path of ['/maintenance', '/accountState', '/users']) await client.seed(path, null);
    await client.seed('/config', { sync: { pushEnabled: true, minWriteSchema: 1, minReadSchema: 1 } });
    await client.seed(`/users/${uid}`, current);
    await client.seed('/users/other', current);
  };

  before(async () => {
    context.fileWith('backup.json', JSON.stringify({ users: { [uid]: fixture().backup, other: { rows: {} } } }));
    await loadRules(namespace);
    connection = connect(targetFrom(env, 'RESTORE_DATABASE_URL'), null);
    context.db = connection.db;
  });
  beforeEach(() => context.reset());
  after(async () => {
    rmSync(files, { recursive: true, force: true });
    await connection.close();
  });

  /** One command with prepared answers; `error` is what ended it. Four rows per part, so that there are many parts. */
  context.call = async (command, options = {}, { hooks, wait = () => {}, answers = [namespace, uid], maxRows = 4 } = {}) => {
    const said = [];
    const waits = [];
    const left = [...answers];
    const db = tapped(context.db, hooks);
    const ask = async (prompt) => {
      said.push(prompt);
      const answer = left.shift();
      return (typeof answer === 'function' ? await answer() : answer) ?? null;
    };
    const session = {
      db, ask, maxRows,
      say: (text) => said.push(text),
      confirm: confirmBoth(namespace, ask),
      wait: async (ms) => { waits.push(ms); await wait(ms); },
    };
    const outcome = { result: undefined, error: undefined };
    try {
      outcome.result = await commands[command](session, options);
    } catch (error) {
      outcome.error = error;
      said.push(String(error.message));
    }
    return { ...outcome, said: said.join('\n'), waits, writes: db.writes() };
  };
  context.run = (options, hooks) => context.call('run', { file: context.file, uid, ...options }, hooks);
  context.resume = (options, hooks) => context.call('resume', options, { answers: [namespace], ...hooks });
  return context;
}

/** What a device receives apart from numbers that grow with every try. */
export const contentOf = (rows) =>
  Object.fromEntries(Object.entries(rows).map(([key, { rev, updatedAt, deletedAt, ...row }]) => [key, { ...row, deleted: deletedAt !== undefined }]));

export const withoutTimes = (rows) =>
  Object.fromEntries(Object.entries(rows).map(([key, { updatedAt, deletedAt, ...row }]) => [key, { ...row, deleted: deletedAt !== undefined }]));
