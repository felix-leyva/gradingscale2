import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, describe, test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { codeOf, handOver, report, reportPerson } from '../../test/support/sharing.mjs';
import { answered, targetFrom } from '../database.mjs';
import { keyIn } from '../review.mjs';
import { authEmulator, emulator, relay, reviewGroup } from './support.mjs';

const script = fileURLToPath(new URL('../review.mjs', import.meta.url));

/** The real program; each answer is typed when its prompt is there, then the input ends. A function gets the process. */
function cli(args, env, answers = []) {
  return new Promise((resolve) => {
    const child = spawn(process.execPath, [script, ...args], { env: { PATH: process.env.PATH, ...env }, timeout: 20_000 });
    let out = '';
    let err = '';
    let seen = 0;
    child.stdout.on('data', (chunk) => {
      out += chunk;
      const prompts = out.split('> ').length - 1;
      if (prompts <= seen || !out.endsWith('> ')) return;
      seen = prompts;
      const answer = answers.shift();
      if (typeof answer === 'function') answer(child);
      else if (answer !== undefined) child.stdin.write(`${answer}\n`);
      else child.stdin.end();
    });
    child.stderr.on('data', (chunk) => (err += chunk));
    child.on('close', (code) => resolve({ code, out, err }));
  });
}

describe('command line', () => {
  const context = reviewGroup('cli');
  const folder = mkdtempSync(join(tmpdir(), 'review-test-'));
  after(() => rmSync(folder, { recursive: true, force: true }));
  const key = join(folder, 'key.json');
  writeFileSync(key, '{}');
  const real = 'https://demo-name.europe-west1.firebasedatabase.app';

  test('a real target needs https, a database host, no path and a key outside the repository', () => {
    const inside = fileURLToPath(new URL('../package.json', import.meta.url));
    const target = (url, keyPath = key) => targetFrom({ REVIEW_DATABASE_URL: url, GOOGLE_APPLICATION_CREDENTIALS: keyPath }, 'REVIEW_DATABASE_URL', 'production');

    assert.equal(target(real).name, 'demo-name');
    for (const url of [undefined, 'nonsense', real.replace('https', 'http'), 'https://example.com', 'https://firebaseio.com.example.com', `${real}/shared`, `${real}?ns=other`, `${real}:8443`, 'https://u@demo-name.firebaseio.com']) {
      assert.throws(() => target(url), Error, String(url));
    }
    assert.throws(() => target(real, ''), /GOOGLE_APPLICATION_CREDENTIALS/);
    assert.throws(() => target(real, join(folder, 'missing.json')), /does not exist/);
    assert.throws(() => target(real, inside), /inside the repository/);
    assert.throws(() => target(real, fileURLToPath(new URL('../../../README.md', import.meta.url))), /inside the repository/);
  });

  test('the emulator has to be on this computer and the URL has to name the namespace', () => {
    const target = (host, url) => targetFrom({ FIREBASE_DATABASE_EMULATOR_HOST: host, REVIEW_DATABASE_URL: url });

    assert.equal(target('localhost:9000', 'http://localhost:9000?ns=demo-x').name, 'demo-x');
    assert.throws(() => target('example.com:9000', 'http://localhost:9000?ns=demo-x'), /not on this computer/);
    assert.throws(() => target('127.0.0.1:9000', real), /no \?ns=/);
  });

  test('a database of the other environment is refused before it is opened', async () => {
    const development = 'https://demo-name-test.europe-west1.firebasedatabase.app';
    for (const [url, flags, message] of [
      [real, ['--env', 'development'], /names a production database, but the run is for development/],
      [development, ['--env', 'production'], /names a development database, but the run is for production/],
      [real, [], /A real database needs "--env/],
      [development, [], /A real database needs "--env/],
    ]) {
      const { code, out, err } = await cli(['list', ...flags], { REVIEW_DATABASE_URL: url, GOOGLE_APPLICATION_CREDENTIALS: key });
      assert.equal(code, 1);
      assert.match(err, message);
      assert.equal(out, '');
    }
  });

  test('an emulator is development, with the flag or without it', async () => {
    assert.equal((await cli(['--env', 'development', 'list'], context.env)).code, 0);

    const { code, err } = await cli(['list', '--env', 'production'], context.env);
    assert.equal(code, 1);
    assert.match(err, /needs the real database/);
  });

  test('the database and the sign-in are both emulators or both real', async () => {
    const withoutAuth = { ...context.env, FIREBASE_AUTH_EMULATOR_HOST: undefined };
    const onlyAuth = { FIREBASE_AUTH_EMULATOR_HOST: authEmulator, REVIEW_DATABASE_URL: real, GOOGLE_APPLICATION_CREDENTIALS: key };
    const remoteAuth = { ...context.env, FIREBASE_AUTH_EMULATOR_HOST: 'example.com:9099' };
    for (const [args, env, message] of [
      [['list'], withoutAuth, /^Set both/],
      [['list', '--env', 'production'], onlyAuth, /^Set both/],
      [['find', 'Essay'], remoteAuth, /not on this computer/],
    ]) {
      const { code, out, err } = await cli(args, env);
      assert.equal(code, 1);
      assert.match(err, message);
      assert.equal(out, '');
    }
  });

  test('find takes a text with spaces and writes nothing', async () => {
    const id = await context.listed('Anna', { name: 'The long essay' });
    const before = await context.everything();

    const { code, out } = await cli(['find', 'long essay'], context.env);

    assert.equal(code, 0);
    assert.match(out, new RegExp(`^${id}  "rubrics" "DE" "The long essay"`, 'm'));
    assert.deepEqual(await context.everything(), before);
  });

  test('wrong arguments and targets exit with the usage', async () => {
    for (const [args, env] of [
      [['list'], {}],
      [['list'], { REVIEW_DATABASE_URL: 'http://example.com' }],
      [[], context.env],
      [['wipe'], context.env],
      [['toString'], context.env],
      [['list', 'extra'], context.env],
      [['takedown'], context.env],
      [['takedown', '../items'], context.env],
      [['ban'], context.env],
      [['ban', '../items'], context.env],
      [['find'], context.env],
      [['find', ' \u200b '], context.env],
      [['find', 'Two', 'words'], context.env],
    ]) {
      const { code, err } = await cli(args, env);
      assert.equal(code, 1, args.join(' '));
      assert.match(err, /Usage: node review\.mjs/);
    }
    assert.equal(await context.everything(), null);
  });

  test('an unreadable key is not quoted', async () => {
    const broken = join(folder, 'broken.json');
    writeFileSync(broken, 'SECRET-BYTES');

    const { code, err } = await cli(['list', '--env', 'production'], { REVIEW_DATABASE_URL: real, GOOGLE_APPLICATION_CREDENTIALS: broken });

    assert.equal(code, 1);
    assert.match(err, /cannot be read as JSON/);
    assert.doesNotMatch(err, /SECRET/);
  });

  test('list prints the target and writes nothing', async () => {
    const id = await context.waiting('Anna');
    const before = await context.everything();

    const { code, out } = await cli(['list'], context.env);

    assert.equal(code, 0);
    assert.ok(out.startsWith(`Target: development http://${emulator}/?ns=${context.namespace} (EMULATOR ${emulator})`));
    assert.match(out, new RegExp(`pending  ${id}  "rubrics" "DE" "Essay"`));
    assert.deepEqual(await context.everything(), before);
  });

  test('a wrong name writes nothing, the right one writes', async () => {
    const id = await context.waiting('Anna');
    const before = await context.everything();

    const refused = await cli(['review'], context.env, ['a', 'demo-gradingscale']);
    assert.equal(refused.code, 1);
    assert.match(refused.err, /Nothing was written/);
    assert.deepEqual(await context.everything(), before);

    const approved = await cli(['review'], context.env, ['a', context.namespace]);
    assert.equal(approved.code, 0, approved.err);
    assert.match(approved.out, /Done\./);
    assert.equal(await context.peek(`items/${id}/listed`), true);
  });

  test('the end of the input at a prompt quits', async () => {
    await context.waiting('Anna');
    const before = await context.everything();

    for (const answers of [[], ['r']]) {
      const { code } = await cli(['review'], context.env, answers);
      assert.equal(code, 0);
    }
    assert.deepEqual(await context.everything(), before);
  });

  test('the end of the input at a ban question takes nothing down', async () => {
    const id = await context.listed('Anna');
    assert.equal((await context.patch('Anna', await handOver(context.client, 'Anna', 'Ben', [id]))).status, 200);
    await report(context.client, 'Reader', id);
    const before = await context.everything();

    // Ctrl-D at the second ban question.
    const { code, err } = await cli(['reports'], context.env, ['t', 'y', 'y', context.namespace]);

    assert.equal(code, 1, err);
    assert.match(err, /^The input ended at a ban question/);
    assert.deepEqual(await context.everything(), before);
  });

  test('input which closes between two takedowns stops before the next', async () => {
    const [reported, other] = ['A'.repeat(22), 'B'.repeat(22)];
    for (const id of [reported, other]) await context.listed('Anna', { id });
    assert.equal((await reportPerson(context.client, 'Reader', reported, { by: codeOf(context.client, 'Anna') })).status, 200);

    // The input ends with the last answer, while no other question is open.
    const last = (child) => child.stdin.end(`${context.namespace}\n`);
    const { code, err } = await cli(['reports'], context.env, ['t', 'y', 'n', last]);

    assert.equal(code, 1, err);
    assert.match(err, /^The input was closed/);
    assert.ok(await context.peek(`items/${reported}`));
  });

  test('a database operation without an answer ends the run', async () => {
    const why = await new Promise((resolve) => answered(new Promise(() => {}), 10, resolve));

    assert.equal(why, 'No answer from the database');
  });

  test('a key that is not a service-account key is refused', () => {
    const wrong = join(folder, 'wrong.json');
    for (const content of ['null', '5', '"demo"', '[]', '{}', '{"project_id":1}']) {
      writeFileSync(wrong, content);
      assert.throws(() => keyIn(wrong), /no project_id/, content);
    }
    writeFileSync(wrong, '{"project_id":"demo-x"}');
    assert.equal(keyIn(wrong).project_id, 'demo-x');
  });

  test('a lost connection ends the run while it waits for an answer', async () => {
    await context.waiting('Anna');
    const { host, drop } = await relay();
    const env = { FIREBASE_DATABASE_EMULATOR_HOST: host, FIREBASE_AUTH_EMULATOR_HOST: authEmulator, REVIEW_DATABASE_URL: `http://${host}?ns=${context.namespace}` };

    const { code, err } = await cli(['review'], env, [drop]);
    drop();

    assert.equal(code, 1);
    assert.match(err, /Connection lost.* then run again/);
  });
});
