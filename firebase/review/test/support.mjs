// Shares are made the way the app makes them; the script's functions work on them through the Admin SDK.
import { randomBytes } from 'node:crypto';
import { connect as openSocket, createServer } from 'node:net';
import { after, before, beforeEach } from 'node:test';
import { getAuth } from 'firebase-admin/auth';
import { emulatorClient, loadRules } from '../../test/support/emulator.mjs';
import { published, removal, SHARED } from '../../test/support/sharing.mjs';
import { connect, targetFrom } from '../database.mjs';
import { commands, confirmation } from '../review.mjs';

export { SHARED };

export const emulator = process.env.FIREBASE_DATABASE_EMULATOR_HOST;
if (!emulator) throw new Error('These tests write to the database: run them under the emulator only.');
export const authEmulator = process.env.FIREBASE_AUTH_EMULATOR_HOST;
if (!authEmulator) throw new Error('These tests delete sign-ins: run them under the sign-in emulator only.');

const PROJECT = 'demo-gradingscale';

async function clearSignIns() {
  const cleared = await fetch(`http://${authEmulator}/emulator/v1/projects/${PROJECT}/accounts`, { method: 'DELETE' });
  if (!cleared.ok) throw new Error(`Clearing the sign-ins failed: ${cleared.status}`);
}

/** A namespace per test file, the committed rules in it, an empty tree before each test. */
export function reviewGroup(group) {
  const namespace = `demo-gradingscale-review-${group}`;
  const env = {
    FIREBASE_DATABASE_EMULATOR_HOST: emulator,
    FIREBASE_AUTH_EMULATOR_HOST: authEmulator,
    REVIEW_DATABASE_URL: `http://${emulator}?ns=${namespace}`,
  };
  const context = { namespace, env, client: emulatorClient(namespace, randomBytes(4).toString('hex')) };
  let connection;

  before(async () => {
    await loadRules(namespace);
    connection = connect(targetFrom(env), null, { projectId: PROJECT });
    context.db = connection.db;
    context.auth = getAuth(connection.app);
  });
  beforeEach(async () => {
    await clearSignIns();
    await context.client.seed('/shared', null);
    await context.client.seed('/banned', null);
    await context.client.seed('/config', { sharing: { enabled: true, anonymousEnabled: true } });
  });
  after(() => connection.close());

  context.peek = (path) => context.client.peek(`${SHARED}/${path}`);
  context.seed = (path, value) => context.client.seed(`${SHARED}/${path}`, value);
  context.everything = () => context.client.peek(SHARED);
  context.banned = () => context.client.peek('/banned');
  context.waiting = (role, options = {}) => published(context.client, role, { anonymous: true, ...options });
  context.listed = (role, options = {}) => published(context.client, role, options);
  context.createdAt = (id) => context.peek(`items/${id}/createdAt`);
  context.patch = (role, body) => context.client.send('PATCH', SHARED, { token: context.client.token(role), body });
  context.stopSharing = (role, id) => context.patch(role, removal(context.client.uid(role), id));
  context.setOwner = async (role, id, owner) => {
    const response = await context.patch(role, { [`owners/${id}`]: owner });
    if (response.status !== 200) throw new Error(`Changing the owner failed: ${response.status}`);
  };
  return context;
}

/** A run of one command with prepared answers; `asked` and `said` are what a person would have seen, `log` both in order. */
export async function run(context, command, answers = [], id = undefined) {
  const said = [];
  const asked = [];
  const log = [];
  // An answer may be a function: what happens while the person thinks, and then their answer.
  const ask = async (prompt) => {
    asked.push(prompt);
    log.push(prompt);
    const answer = answers.shift();
    return (typeof answer === 'function' ? await answer() : answer) ?? null;
  };
  const say = (text) => {
    said.push(text);
    log.push(text);
  };
  await commands[command]({ db: context.db, auth: context.auth, ask, say, confirm: confirmation(context.namespace, ask) }, id);
  return { asked, said: said.join('\n'), log: log.join('\n'), unused: answers };
}

/** The emulator behind a port of our own, so that one run can lose its connection. */
export async function relay() {
  const [host, port] = emulator.split(':');
  const sockets = [];
  const server = createServer((client) => {
    const upstream = openSocket(Number(port), host);
    for (const socket of [client, upstream]) sockets.push(socket.on('error', () => {}));
    client.pipe(upstream).pipe(client);
  });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const drop = () => {
    server.close();
    for (const socket of sockets) socket.destroy();
  };
  return { host: `127.0.0.1:${server.address().port}`, drop };
}
