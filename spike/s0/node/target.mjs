// The only way to a CLI call or a REST URL of the database: it refuses anything but the S0 test instance.
import { spawn } from 'node:child_process';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { redact, secret } from './redact.mjs';
import { retry } from './retry.mjs';

const LOCAL = ['127.0.0.1', 'localhost'];
const NAME = /^[a-z0-9][a-z0-9-]*-s0-test$/;
const PROJECT = /^[a-z0-9][a-z0-9-]*$/;

function instanceOf(parsed, rehearse) {
  if (rehearse) {
    if (!LOCAL.includes(parsed.hostname)) throw new Error('Refusing: a rehearsal runs against localhost only');
    return parsed.searchParams.get('ns');
  }
  if (parsed.protocol !== 'https:') throw new Error('Refusing: the instance URL has to be https');
  const [name, ...domain] = parsed.hostname.split('.');
  if (!/^(firebaseio\.com|[a-z0-9-]+\.firebasedatabase\.app)$/.test(domain.join('.'))) {
    throw new Error('Refusing: not a Realtime Database host');
  }
  return name;
}

/** A variable left from a rehearsal would send the real run's CLI calls somewhere else. */
function realEnvironment() {
  const kept = Object.entries(process.env).filter(([name]) => name !== 'FIREBASE_DATABASE_EMULATOR_HOST' && !/^FIREBASE_\w+_URL$/.test(name));
  return Object.fromEntries(kept);
}

export function target({ url, project, rehearse = false, firebase = 'firebase', timeout = 180_000, delays }) {
  const parsed = new URL(url);
  const instance = instanceOf(parsed, rehearse);
  if (!instance || !NAME.test(instance)) throw new Error('Refusing: the instance name does not end in -s0-test');
  if (!project || !PROJECT.test(project)) throw new Error('Refusing: no project id');
  if (!rehearse) {
    secret(instance);
    secret(parsed.hostname);
  }

  /** REST URL of a path; `origin` overrides the host name a device reaches the local emulator by. */
  function rest(path, query = {}, origin = parsed.origin) {
    const address = new URL(path === '/' ? '/.json' : `${path}.json`, origin);
    if (rehearse) address.searchParams.set('ns', instance);
    for (const [name, value] of Object.entries(query)) address.searchParams.set(name, value);
    return address;
  }

  async function once(args, directory) {
    // In a process group of its own, so a Ctrl-C does not kill the deploy the cleanup is making.
    const child = spawn(firebase, [...args, '--project', project, '--non-interactive'], {
      cwd: directory,
      env: rehearse ? process.env : realEnvironment(),
      stdio: ['ignore', 'pipe', 'pipe'],
      detached: true,
    });
    let output = '';
    child.stdout.on('data', (chunk) => { output += chunk; });
    child.stderr.on('data', (chunk) => { output += chunk; });
    const timer = setTimeout(() => child.kill('SIGKILL'), timeout);
    try {
      const code = await new Promise((resolve, reject) => {
        child.on('error', reject);
        child.on('close', resolve);
      });
      if (code !== 0) throw new Error(redact(`firebase ${args[0]} failed (${code ?? 'killed after the time limit'}): ${output.slice(-600)}`));
      return output;
    } finally {
      clearTimeout(timer);
    }
  }

  /** Runs the CLI in a directory of its own, so its debug log never lands in the repository. */
  const cli = (args, directory) => retry(() => once(args, directory), { delays });

  async function inTemporaryDirectory(work) {
    const directory = await mkdtemp(join(tmpdir(), 's0-cli-'));
    try {
      return await work(directory);
    } finally {
      await rm(directory, { recursive: true, force: true });
    }
  }

  // Without --instance a data command goes to the default instance, which holds real data.
  const data = (command, path, ...options) => {
    if (!path.startsWith('/')) throw new Error(`Not a database path: ${path}`);
    return [command, path, '--instance', instance, ...options];
  };

  const get = (path) => inTemporaryDirectory(async (directory) => {
    await cli(data('database:get', path, '--output', 'out.json'), directory);
    return JSON.parse(await readFile(join(directory, 'out.json'), 'utf8'));
  });

  /** `null` removes the path. `database:remove` is not used: the CLI cannot run it against the emulator. */
  const set = (path, value) => inTemporaryDirectory(async (directory) => {
    if (path === '/') throw new Error('Refusing to write the root');
    await cli(data('database:set', path, '--data', JSON.stringify(value), '--force'), directory);
  });

  /** `deploy` has no --instance flag: a config outside the repository names the one instance, checked before the call. */
  const deploy = (rules) => inTemporaryDirectory(async (directory) => {
    const config = join(directory, 'firebase.json');
    await writeFile(join(directory, 'rules.json'), JSON.stringify(rules));
    await writeFile(config, JSON.stringify({ database: [{ instance, rules: 'rules.json' }] }));
    const written = JSON.parse(await readFile(config, 'utf8'));
    const only = Object.keys(written).join() === 'database' && written.database.length === 1 && written.database[0].instance === instance;
    if (!only) throw new Error('Refusing: the deploy config does not name the test instance alone');
    await cli(['deploy', '--only', 'database', '--config', config], directory);
  });

  return { instance, origin: parsed.origin, rest, get, set, deploy };
}
