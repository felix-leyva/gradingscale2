import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, describe, test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { Stop } from '../stop.mjs';
import { main } from '../switch.mjs';
import { LOGIN } from './credentials.mjs';

const API = 'https://firebasedatabase.googleapis.com/v1beta/';
const FOLDER = 'projects/123/locations/europe-west1/instances/';
const LIST = 'GET projects/demo-project/locations/-/instances';
const folder = mkdtempSync(join(tmpdir(), 'switch-test-'));
const login = join(folder, 'login.json');
writeFileSync(login, JSON.stringify(LOGIN));

const DEVELOPMENT = {
  SWITCH_DATABASE_URL: 'https://demo-x-test.europe-west1.firebasedatabase.app',
  SWITCH_PROJECT: 'demo-project',
  GOOGLE_APPLICATION_CREDENTIALS: login,
};
const PRODUCTION = { ...DEVELOPMENT, SWITCH_DATABASE_URL: 'https://demo-x-eu.europe-west1.firebasedatabase.app' };

/** The project: a list with other databases in front of the one that is meant. */
function fakeApi({ state = 'ACTIVE', type = 'USER_DATABASE', failing } = {}) {
  const requests = [];
  const others = ['demo-x', 'demo-x-test-2', 'other-demo-x-test'].map((name) => ({ name: FOLDER + name, state: 'ACTIVE', type: 'USER_DATABASE' }));
  const fetch = async (url, { method, headers }) => {
    const path = url.slice(API.length);
    requests.push({ call: `${method} ${path}`, headers });
    if (failing && path.endsWith(failing)) return new Response('refused', { status: 403 });
    if (path.endsWith('/instances')) return Response.json({ instances: [...others, ...['demo-x-test', 'demo-x-eu'].map((name) => ({ name: FOLDER + name }))] });
    if (path.endsWith(':disable')) return Response.json({ state: 'DISABLED' });
    if (path.endsWith(':reenable')) return Response.json({ state: 'ACTIVE' });
    return Response.json({ name: path, state, type });
  };
  return { fetch, requests };
}

/** One run with prepared answers; `calls` are what the management API would have got. */
async function run(args, { env = DEVELOPMENT, answers = [], isLogin = true, ...api } = {}) {
  const [said, asked] = [[], []];
  const { fetch, requests } = fakeApi(api);
  const io = { say: (text) => said.push(text), ask: async (prompt) => (asked.push(prompt), answers.shift() ?? null) };
  const credentialIn = () => ({ whose: 'demo', isLogin, credential: { getAccessToken: async () => ({ access_token: 'demo-token' }) } });
  const outcome = await main(args, env, io, { fetch, credentialIn }).then((done) => ({ done }), (error) => ({ error }));
  return { ...outcome, said: said.join('\n'), asked, requests, calls: requests.map(({ call }) => call) };
}

const GET = `GET ${FOLDER}demo-x-test`;
const dev = (command) => [command, '--env', 'development'];

describe('switch of a database', () => {
  after(() => rmSync(folder, { recursive: true, force: true }));

  test('status shows the database and asks nothing', async () => {
    for (const type of ['USER_DATABASE', 'DEFAULT_DATABASE']) {
      const { done, asked, calls, said } = await run(dev('status'), { state: 'DISABLED', type });
      assert.equal(done, true);
      assert.deepEqual(asked, []);
      assert.deepEqual(calls, [LIST, GET]);
      assert.match(said, /^Target: development https:\/\/demo-x-test\./);
      assert.match(said, new RegExp(`Instance: ${FOLDER}demo-x-test\nState: DISABLED\nType: ${type}$`));
    }
  });

  test('switches exactly the named database after its name was typed', async () => {
    for (const [command, state, call, now] of [['off', 'ACTIVE', 'disable', 'DISABLED'], ['on', 'DISABLED', 'reenable', 'ACTIVE']]) {
      const { done, calls, said } = await run(dev(command), { state, answers: ['demo-x-test'] });
      assert.equal(done, true);
      assert.deepEqual(calls, [LIST, GET, `POST ${FOLDER}demo-x-test:${call}`]);
      assert.match(said, new RegExp(`State now: ${now}$`));
    }
    const { done, calls, said } = await run(['off', '--env', 'production'], { env: PRODUCTION, answers: ['demo-x-eu'] });
    assert.equal(done, true);
    assert.equal(calls.at(-1), `POST ${FOLDER}demo-x-eu:disable`);
    assert.match(said, /^Target: PRODUCTION https:\/\/demo-x-eu\./);
  });

  test('another name or the end of the input writes nothing', async () => {
    for (const [command, state] of [['off', 'ACTIVE'], ['on', 'DISABLED']]) {
      for (const answers of [[], ['y'], ['demo-x'], ['demo-x-eu']]) {
        const { error, asked, calls } = await run(dev(command), { state, answers });
        assert.ok(error instanceof Stop);
        assert.equal(asked.length, 1);
        assert.deepEqual(calls, [LIST, GET]);
      }
    }
  });

  test('writes nothing when it is in that state already', async () => {
    for (const [command, state] of [['off', 'DISABLED'], ['on', 'ACTIVE']]) {
      const { done, asked, calls, said } = await run(dev(command), { state });
      assert.equal(done, true);
      assert.deepEqual([asked, calls], [[], [LIST, GET]]);
      assert.match(said, new RegExp(`already ${state}`));
    }
  });

  test('never switches the default database, nor one in an unknown state', async () => {
    for (const command of ['off', 'on']) {
      for (const [instance, message] of [
        [{ state: 'ACTIVE', type: 'DEFAULT_DATABASE' }, /default database/],
        [{ state: 'DISABLED', type: 'DEFAULT_DATABASE' }, /default database/],
        [{ state: 'ACTIVE', type: 'DATABASE_INSTANCE_TYPE_UNSPECIFIED' }, /not a user database/],
        [{ state: 'DELETED' }, /DELETED cannot be switched/],
      ]) {
        const { error, asked, calls } = await run(dev(command), { ...instance, answers: ['demo-x-test'] });
        assert.ok(error instanceof Stop);
        assert.match(error.message, message);
        assert.deepEqual([asked, calls], [[], [LIST, GET]]);
      }
    }
  });

  test('a database which is not in the project is refused', async () => {
    const env = { ...DEVELOPMENT, SWITCH_DATABASE_URL: 'https://demo-unknown-test.europe-west1.firebasedatabase.app' };
    const { error, calls } = await run(dev('off'), { env, answers: ['demo-unknown-test'] });
    assert.match(error.message, /names no database of the project/);
    assert.deepEqual(calls, [LIST]);
  });

  test('a refused change says that the state is open', async () => {
    const { error } = await run(dev('off'), { answers: ['demo-x-test'], failing: ':disable' });
    assert.ok(error instanceof Stop);
    assert.match(error.message, /403.*refused.*look with "status"/);
  });

  test('names the quota project for a login only', async () => {
    for (const [isLogin, project] of [[true, 'demo-project'], [false, undefined]]) {
      const { requests } = await run(dev('off'), { isLogin, answers: ['demo-x-test'] });
      assert.deepEqual(requests.map(({ headers }) => headers['x-goog-user-project']), [project, project, project]);
      assert.ok(requests.every(({ headers }) => headers.authorization === 'Bearer demo-token'));
    }
  });

  test('anything else is refused before the first request', async () => {
    const inRepository = fileURLToPath(new URL('../package.json', import.meta.url));
    for (const [args, env, message] of [
      [['off'], DEVELOPMENT, /A real database needs "--env/],
      [['off', '--env', 'test'], DEVELOPMENT, /Give "--env/],
      [['off', '--env', 'production'], DEVELOPMENT, /names a development database/],
      [dev('off'), PRODUCTION, /names a production database/],
      [['--env', 'development'], DEVELOPMENT, /Usage: node switch/],
      [dev('toString'), DEVELOPMENT, /Usage: node switch/],
      [[...dev('off'), '--force'], DEVELOPMENT, /Usage: node switch/],
      [dev('off'), { ...DEVELOPMENT, FIREBASE_DATABASE_EMULATOR_HOST: '127.0.0.1:9000' }, /emulator has no switch/],
      [dev('off'), { ...DEVELOPMENT, FIREBASE_DATABASE_EMULATOR_HOST: '127.0.0.1:9000', SWITCH_DATABASE_URL: `${DEVELOPMENT.SWITCH_DATABASE_URL}/?ns=demo-x-test` }, /emulator has no switch/],
      [dev('off'), { ...DEVELOPMENT, GOOGLE_APPLICATION_CREDENTIALS: inRepository }, /inside the repository/],
      [dev('off'), { ...DEVELOPMENT, GOOGLE_APPLICATION_CREDENTIALS: undefined }, /GOOGLE_APPLICATION_CREDENTIALS is missing/],
      [dev('off'), { ...DEVELOPMENT, SWITCH_DATABASE_URL: undefined }, /SWITCH_DATABASE_URL is missing/],
      [dev('off'), { ...DEVELOPMENT, SWITCH_PROJECT: undefined }, /SWITCH_PROJECT has to be/],
      [dev('off'), { ...DEVELOPMENT, SWITCH_PROJECT: 'demo/project' }, /SWITCH_PROJECT has to be/],
    ]) {
      const { error, asked, calls } = await run(args, { env, answers: ['demo-x-test'] });
      assert.ok(error instanceof Stop, args.join(' '));
      assert.match(error.message, message);
      assert.deepEqual([asked, calls], [[], []]);
    }
  });

  test('a refusal of the program ends with code 1', () => {
    const script = fileURLToPath(new URL('../switch.mjs', import.meta.url));
    const { status, stderr, stdout } = spawnSync(process.execPath, [script, 'off'], { env: { PATH: process.env.PATH, ...DEVELOPMENT }, encoding: 'utf8' });
    assert.deepEqual([status, stdout], [1, '']);
    assert.match(stderr, /A real database needs "--env/);
  });
});
