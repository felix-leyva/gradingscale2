import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, describe, test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { argumentsFrom } from '../restore.mjs';
import { credentialIn } from '../restoreCredential.mjs';
import { keyIn, Stop } from '../review.mjs';
import { KEY, LOGIN } from './credentials.mjs';
import { relay } from './support.mjs';
import { contentOf, fixture, NAMES, restoreGroup } from './restoreSupport.mjs';

const script = fileURLToPath(new URL('../restore.mjs', import.meta.url));

describe('restore command line', () => {
  const context = restoreGroup('cli');

  /** The real program; `at` runs `then` with the process when that text is printed. */
  const cli = (args, { answers = [], env = context.env, at, then = (child) => child.kill('SIGKILL') } = {}) => new Promise((resolve) => {
    const child = spawn(process.execPath, [script, ...args], { env: { PATH: process.env.PATH, ...env }, timeout: 20_000 });
    const left = [...answers];
    let out = '';
    let err = '';
    child.stdout.on('data', (chunk) => {
      out += chunk;
      if (at && out.includes(at)) then(child);
      if (!out.endsWith('> ')) return;
      if (left.length > 0) child.stdin.write(`${left.shift()}\n`);
      else child.stdin.end();
    });
    child.stderr.on('data', (chunk) => (err += chunk));
    child.on('close', (code) => resolve({ code, out, err }));
  });
  const run = (more = [], options = {}) => cli(['run', context.file, context.uid, ...more], { answers: [context.namespace, context.uid], ...options });
  const folder = mkdtempSync(join(tmpdir(), 'restore-sign-in-'));
  after(() => rmSync(folder, { recursive: true, force: true }));
  const fileOf = (content) => {
    const path = join(folder, 'credentials.json');
    writeFileSync(path, typeof content === 'string' ? content : JSON.stringify(content));
    return path;
  };

  test('signs in with a service-account key or with the own Google login', () => {
    for (const [content, whose, isLogin, kind] of [
      [KEY, 'project "demo-x"', false, 'ServiceAccountCredential'],
      [LOGIN, 'your own Google login', true, 'RefreshTokenCredential'],
    ]) {
      const signIn = credentialIn(fileOf(content));
      assert.equal(signIn.whose, whose);
      assert.equal(signIn.isLogin, isLogin);
      assert.equal(signIn.credential.constructor.name, kind);
    }
  });

  test('any other file is refused, and nothing of it is quoted', () => {
    const without = (content, field) => Object.fromEntries(Object.entries(content).filter(([name]) => name !== field));
    const refused = (content, message) => assert.throws(
      () => credentialIn(fileOf(content)),
      (error) => error instanceof Stop && message.test(error.message) && !/SECRET/.test(error.message),
      JSON.stringify(content),
    );

    refused('SECRET-BYTES', /cannot be read as JSON/);
    for (const content of ['null', '5', '[]', '{}', { ...LOGIN, type: 'external_account' }, without(LOGIN, 'type')]) {
      refused(content, /neither a service-account key .* nor the login file/);
    }
    for (const field of ['client_id', 'client_secret', 'refresh_token']) {
      for (const content of [without(LOGIN, field), { ...LOGIN, [field]: '' }, { ...LOGIN, [field]: 1 }]) refused(content, /login file is incomplete/);
    }
    for (const content of [without(KEY, 'client_email'), without(KEY, 'private_key'), { ...KEY, private_key: 'SECRET-KEY' }]) {
      refused(content, /not a complete service-account key/);
    }
  });

  test('the scripts which ask for a key refuse the login file', () => {
    assert.throws(() => keyIn(fileOf(LOGIN)), /no project_id/);
  });

  test('an incomplete login file ends the run before the target is opened', async () => {
    const env = { RESTORE_DATABASE_URL: 'https://demo-name.europe-west1.firebasedatabase.app', GOOGLE_APPLICATION_CREDENTIALS: fileOf({ ...LOGIN, client_id: '' }) };

    const { code, out, err } = await cli(['resume', '--env', 'production'], { env });

    assert.equal(code, 1);
    assert.match(err, /login file is incomplete/);
    assert.doesNotMatch(err, /SECRET/);
    assert.equal(out, '');
  });

  test('arguments', () => {
    const options = { file: 'f', uid: 'u' };
    assert.deepEqual(argumentsFrom(['check', 'f', 'u']), { command: 'check', options });
    assert.deepEqual(argumentsFrom(['run', 'f', 'u', '--min-epoch', '12']), { command: 'run', options: { ...options, minEpoch: 12 } });
    assert.deepEqual(argumentsFrom(['run', 'f', 'u', '--again']), { command: 'run', options: { ...options, again: true } });
    for (const flags of [['--min-epoch', '12', '--again'], ['--again', '--min-epoch', '12']]) {
      assert.deepEqual(argumentsFrom(['run', 'f', 'u', ...flags]), { command: 'run', options: { ...options, minEpoch: 12, again: true } });
    }
    assert.deepEqual(argumentsFrom(['resume', '--incomplete']), { command: 'resume', options: { incomplete: true } });
    for (const args of [
      [], ['wipe'], ['toString'], ['check'], ['run', 'f'], ['run', 'f', 'a/b'], ['run', 'f', ''], ['run', 'f', 'x'.repeat(129)], ['check', 'f', 'u', '--min-epoch', '2'],
      ['run', 'f', 'u', '--min-epoch'], ['run', 'f', 'u', '--min-epoch', '0'], ['run', 'f', 'u', '--min-epoch', '1.5'], ['run', 'f', 'u', '--min-epoch', '-1'],
      ['run', 'f', 'u', '--min-epoch', '2', 'x'], ['run', 'f', 'u', '--force'],
      ['run', 'f', 'u', '--again', '--again'], ['run', 'f', 'u', '--min-epoch', '--again'], ['run', 'f', 'u', '--min-epoch', '2', '--min-epoch', '3'], ['check', 'f', 'u', '--again'], ['resume', '--again'], ['resume', 'x'], ['resume', '--incomplete', 'x'],
    ]) assert.throws(() => argumentsFrom(args), /Usage: node restore/, args.join(' '));
  });

  test('a wrong target is refused before anything is read', async () => {
    for (const env of [{}, { ...context.env, FIREBASE_DATABASE_EMULATOR_HOST: 'example.com:9000' }, { REVIEW_DATABASE_URL: context.env.RESTORE_DATABASE_URL }]) {
      const { code, err } = await run([], { env });
      assert.equal(code, 1);
      assert.match(err, /RESTORE_DATABASE_URL|not on this computer/);
    }
  });

  test('a database of the other environment is refused before anything is read', async () => {
    const GOOGLE_APPLICATION_CREDENTIALS = fileOf(LOGIN);
    for (const [name, flags, message] of [
      ['demo-name', ['--env', 'development'], /names a production database/],
      ['demo-name-test', ['--env', 'production'], /names a development database/],
      ['demo-name-test', [], /A real database needs "--env/],
    ]) {
      const { code, out, err } = await run(flags, { env: { RESTORE_DATABASE_URL: `https://${name}.europe-west1.firebasedatabase.app`, GOOGLE_APPLICATION_CREDENTIALS } });
      assert.equal(code, 1);
      assert.match(err, message);
      assert.equal(out, '');
    }
  });

  test('restores after both names were typed', async () => {
    const before = await context.peek('/');
    const refused = await run([], { answers: [context.namespace, 'other'] });
    assert.equal(refused.code, 1);
    assert.match(refused.err, /Nothing was written/);
    assert.doesNotMatch(refused.err, /still be off/);
    assert.deepEqual(await context.peek('/'), before);

    const { code, out, err } = await run();

    assert.equal(code, 0, err);
    assert.match(out, /pushEnabled is now true\.\n$/);
    assert.equal(err, '');
    assert.doesNotMatch(out, NAMES);
    assert.deepEqual(contentOf((await context.account()).rows), contentOf(fixture().expected.rows));

    const restored = await context.peek('/');
    const second = await run();
    assert.equal(second.code, 1);
    assert.match(second.err, /already restored/);
    assert.doesNotMatch(second.err, /still be off/);
    assert.deepEqual(await context.peek('/'), restored);
    assert.equal((await run(['--again'])).code, 0);
  });

  test('ends with an error while writes stay off', async () => {
    await context.setSwitch(false);

    const { code, out } = await run();

    assert.equal(code, 1);
    assert.match(out, /is restored/);
    assert.match(out, /Writes are OFF for all teachers/);
  });

  test('killed in the pause: resume says what to do, run finishes', async () => {
    await run([], { at: 'Writes are off' });
    assert.equal(await context.pushEnabled(), false);

    const resumed = await cli(['resume']);
    assert.equal(resumed.code, 1);
    assert.match(resumed.err, /use "run" again/);
    assert.match(resumed.err, /still be off/);
    assert.doesNotMatch(resumed.err, /restore\.mjs resume"/, 'it has just refused');

    assert.equal((await run()).code, 0);
    assert.equal(await context.pushEnabled(), true);
    assert.equal(await context.record(), null);
  });

  test('a connection lost in the pause ends the run and tells that writes can be off', async () => {
    const { host, drop } = await relay();
    const env = { FIREBASE_DATABASE_EMULATOR_HOST: host, RESTORE_DATABASE_URL: `http://${host}?ns=${context.namespace}` };

    const { code, err } = await run([], { env, at: 'Writes are off', then: drop });
    drop();

    assert.equal(code, 1);
    assert.match(err, /Connection lost.* go on with "node restore\.mjs resume"/);
    assert.match(err, /still be off.* start with "node restore\.mjs resume"/);
    assert.doesNotMatch(err, /run again/);
    assert.equal(await context.pushEnabled(), false);
  });
});
