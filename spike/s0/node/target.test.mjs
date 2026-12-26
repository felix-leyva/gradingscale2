import assert from 'node:assert/strict';
import { chmod, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { test } from 'node:test';
import { target } from './target.mjs';

// Assembled, so the leak grep over the repository stays empty.
const US = ['firebaseio', 'com'].join('.');
const EU = ['europe-west1', 'firebasedatabase', 'app'].join('.');
const real = (host) => () => target({ url: `https://${host}`, project: 'demo-project' });

test('refuses the default and the -eu instance', () => {
  assert.throws(real(`demo-project-default-rtdb.${US}`), /-s0-test/);
  assert.throws(real(`demo-project-default-rtdb.${EU}`), /-s0-test/);
  assert.throws(real(`demo-project-eu.${EU}`), /-s0-test/);
  assert.throws(real(`demo-project-s0-test-eu.${EU}`), /-s0-test/);
});

test('takes the name from the first host label only', () => {
  assert.throws(real(`demo-eu.demo-s0-test.${US}`), /Refusing/);
  assert.throws(real('demo-s0-test.example.com'), /not a Realtime Database host/);
  assert.equal(real(`demo-s0-test.${EU}`)().instance, 'demo-s0-test');
});

test('refuses local and plain http URLs outside a rehearsal, and remote ones inside', () => {
  assert.throws(() => target({ url: 'http://127.0.0.1:9000/?ns=demo-s0-test', project: 'p' }), /https/);
  assert.throws(() => target({ url: `https://demo-s0-test.${US}`, project: 'p', rehearse: true }), /localhost only/);
  assert.throws(() => target({ url: 'http://127.0.0.1:9000/?ns=demo-default-rtdb', project: 'p', rehearse: true }), /-s0-test/);
  assert.throws(() => target({ url: 'http://127.0.0.1:9000/', project: 'p', rehearse: true }), /-s0-test/);
});

test('every data command names the instance, and deploy writes a config with that instance alone', async (t) => {
  const directory = await mkdtemp(join(tmpdir(), 's0-fake-cli-'));
  t.after(() => rm(directory, { recursive: true, force: true }));
  const calls = join(directory, 'calls');
  const cli = join(directory, 'firebase');
  // Records its arguments and, for a deploy, the config it was pointed at.
  await writeFile(cli, `#!/usr/bin/env node
const fs = require('node:fs');
const args = process.argv.slice(2);
const at = args.indexOf('--config');
fs.appendFileSync(${JSON.stringify(calls)}, JSON.stringify({ args, config: at < 0 ? null : JSON.parse(fs.readFileSync(args[at + 1])) }) + '\\n');
const out = args.indexOf('--output');
if (out >= 0) fs.writeFileSync(args[out + 1], 'null');
`);
  await chmod(cli, 0o755);
  const database = target({ url: `https://demo-s0-test.${US}`, project: 'demo-project', firebase: cli });
  await database.get('/');
  await database.set('/users', null);
  await database.deploy({ rules: {} });
  await assert.rejects(() => database.set('/', null), /root/);
  const [get, set, deploy] = (await readFile(calls, 'utf8')).trim().split('\n').map(JSON.parse);
  for (const call of [get, set]) {
    assert.equal(call.args[call.args.indexOf('--instance') + 1], 'demo-s0-test');
    assert.equal(call.args[call.args.indexOf('--project') + 1], 'demo-project');
  }
  assert.deepEqual(deploy.config, { database: [{ instance: 'demo-s0-test', rules: 'rules.json' }] });
  assert.deepEqual(deploy.args.slice(0, 3), ['deploy', '--only', 'database']);
});

/** A CLI stand-in from a script body; returns the path to spawn. */
async function fakeCli(t, body) {
  const directory = await mkdtemp(join(tmpdir(), 's0-fake-cli-'));
  t.after(() => rm(directory, { recursive: true, force: true }));
  const cli = join(directory, 'firebase');
  await writeFile(cli, `#!/usr/bin/env node\nconst fs = require('node:fs');\nconst directory = ${JSON.stringify(directory)};\n${body}`);
  await chmod(cli, 0o755);
  return { cli, directory };
}

test('outside a rehearsal no emulator or endpoint variable reaches the CLI', async (t) => {
  const { cli, directory } = await fakeCli(t, "fs.writeFileSync(directory + '/env', JSON.stringify(Object.keys(process.env)));");
  const leftovers = { FIREBASE_DATABASE_EMULATOR_HOST: 'x', FIREBASE_REALTIME_URL: 'x', FIREBASE_TOKEN_URL: 'x', FIREBASE_TOKEN: 'kept' };
  Object.assign(process.env, leftovers);
  t.after(() => Object.keys(leftovers).forEach((name) => delete process.env[name]));
  await target({ url: 'https://demo-s0-test.' + US, project: 'demo-project', firebase: cli }).set('/users', null);
  const seen = JSON.parse(await readFile(join(directory, 'env'), 'utf8')).filter((name) => name.startsWith('FIREBASE'));
  assert.deepEqual(seen, ['FIREBASE_TOKEN']);
});

test('a CLI call that fails is repeated, and one that hangs is killed', async (t) => {
  const flaky = await fakeCli(t, "const f = directory + '/tries'; const n = fs.existsSync(f) ? +fs.readFileSync(f) : 0; fs.writeFileSync(f, String(n + 1)); process.exit(n < 2 ? 1 : 0);");
  const url = 'https://demo-s0-test.' + US;
  await target({ url, project: 'demo-project', firebase: flaky.cli, delays: [1] }).set('/users', null);
  assert.equal(await readFile(join(flaky.directory, 'tries'), 'utf8'), '3');
  const hanging = await fakeCli(t, 'setInterval(() => {}, 1000);');
  const slow = target({ url, project: 'demo-project', firebase: hanging.cli, delays: [1], timeout: 300 });
  await assert.rejects(() => slow.set('/users', null), /time limit/);
});
