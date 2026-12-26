// The one batch against the real S0 test instance (plan section 3). Rehearsed first against the emulator
// with --rehearse: the same code, other base URLs and tokens, no wait for the expiry.
//
//   real-check.mjs --out <log> --agents desktop,web,android --android-serial emulator-NNNN \
//                  --web-dist <dir> --jvm-libs <dir>
//   real-check.mjs --cleanup                 after a killed or failed run: closes, empties, deletes the users
//   rehearse.sh <dir> --short-expiry ...     a rehearsal that also runs the lines behind the hour of waiting
//
// A real run refuses to start without all three listeners, and uses no user before each of them has
// reached the instance: there are users for one run only.
import { execFileSync } from 'node:child_process';
import { mkdir, readFile, writeFile } from 'node:fs/promises';
import { homedir } from 'node:os';
import { dirname, join } from 'node:path';
import { parseArgs } from 'node:util';
import { cases } from '../../../firebase/test/support/cases.mjs';
import { problemsOf, runCase } from '../../../firebase/test/support/runner.mjs';
import { NOW, batch, rowKey, upsert } from '../../../firebase/test/support/sync.mjs';
import { startAgents } from './agents.mjs';
import { USER_LIMIT, authApi, createUser, userStore } from './auth.mjs';
import { cleanup, readMarker } from './cleanup.mjs';
import { realClient } from './client.mjs';
import { keepListening, reachInstance } from './listeners.mjs';
import { headerChecks, observe, observeStream } from './observations.mjs';
import { checkInputs } from './preflight.mjs';
import { SHORT_MINUTE, checkShortExpiry, expireSoon, revokeSynthetically } from './rehearsal.mjs';
import { describeError, log, logTo } from './redact.mjs';
import { sleep } from './retry.mjs';
import { seal } from './seal.mjs';
import { sessions as userSessions } from './sessions.mjs';
import { target } from './target.mjs';
import { timestampRun } from './timestamps.mjs';

const ANONYMOUS_CLAUSE = "auth.token.firebase.sign_in_provider !== 'anonymous'";
const ROLES = ['A', 'B', 'C'];

const { values: options } = parseArgs({
  options: {
    rehearse: { type: 'boolean', default: false },
    cleanup: { type: 'boolean', default: false },
    out: { type: 'string' },
    agents: { type: 'string', default: '' },
    'android-serial': { type: 'string' },
    'web-dist': { type: 'string' },
    'jvm-libs': { type: 'string' },
    'google-services': { type: 'string' },
    'short-expiry': { type: 'boolean', default: false },
  },
});
const rehearse = options.rehearse;
const shortExpiry = options['short-expiry'];
const minute = shortExpiry ? SHORT_MINUTE : 60_000;

/** The file is not in git, so it is read where the user keeps it: in the main checkout, also from a worktree. */
function googleServices() {
  const git = ['rev-parse', '--path-format=absolute', '--git-common-dir'];
  const repository = execFileSync('git', git, { cwd: import.meta.dirname, encoding: 'utf8' }).trim();
  return options['google-services'] ?? join(dirname(repository), 'androidApp/google-services.json');
}

async function instanceUrl() {
  if (process.env.RTDB_S0_TEST_URL) return process.env.RTDB_S0_TEST_URL;
  if (rehearse) throw new Error('A rehearsal needs RTDB_S0_TEST_URL');
  const properties = await readFile(join(homedir(), '.config/gradingscale2/firebase-eu.properties'), 'utf8');
  return /^RTDB_S0_TEST_URL=(.+)$/m.exec(properties)?.[1].trim().replaceAll('\\:', ':');
}

async function connection() {
  const url = await instanceUrl();
  if (rehearse) {
    const stateDirectory = process.env.S0_STATE_DIR;
    if (!stateDirectory || !process.env.S0_FAKE_AUTH) throw new Error('A rehearsal needs S0_STATE_DIR and S0_FAKE_AUTH');
    if (stateDirectory.startsWith(join(homedir(), '.config'))) throw new Error('A rehearsal keeps its state apart from the real one');
    return { url, project: 'demo-gradingscale', apiKey: 'rehearsal-key', authBase: process.env.S0_FAKE_AUTH, stateDirectory };
  }
  const services = JSON.parse(await readFile(googleServices(), 'utf8'));
  return {
    url,
    project: services.project_info.project_id,
    apiKey: services.client[0].api_key[0].current_key,
    authBase: undefined,
    stateDirectory: join(homedir(), '.config/gradingscale2'),
  };
}

async function committedRules() {
  const text = await readFile(new URL('../../../firebase/database.rules.json', import.meta.url), 'utf8');
  const clauses = text.split(ANONYMOUS_CLAUSE).length - 1;
  if (clauses !== 8) throw new Error(`Expected 8 anonymous clauses in the rules, found ${clauses}`);
  return { unmodified: JSON.parse(text), adapted: JSON.parse(text.replaceAll(ANONYMOUS_CLAUSE, 'true')) };
}

const outcome = [];
function record(name, passed, detail = {}) {
  outcome.push({ name, passed });
  log(passed ? 'pass' : 'FAIL', { name, ...detail });
}

const brief = (results) => results.map(({ body, ...rest }) => ({ ...rest, body: JSON.stringify(body)?.slice(0, 160) }));

async function runCases(client, ruleset) {
  const contexts = new Map();
  for (const testCase of cases.filter((candidate) => candidate.real === ruleset)) {
    try {
      for (const role of ROLES) await client.sessions.freshen(role);
      const result = await runCase(testCase, client);
      contexts.set(testCase.name, result.context);
      const problems = problemsOf(result);
      record(`${ruleset}: ${testCase.name}`, problems.length === 0, { problems, refused: brief(result.refused), control: brief(result.control) });
    } catch (error) {
      record(`${ruleset}: ${testCase.name}`, false, { error: describeError(error) });
    }
  }
  return contexts;
}

async function phase(name, work) {
  log('phase', { name });
  try {
    await work();
  } catch (error) {
    record(name, false, { error: describeError(error) });
  }
}

/** The URL one platform listens on; the Android emulator reaches this computer's emulator by another name. */
function urlFor(database, path, query = {}) {
  return (platform) => {
    const origin = rehearse && platform === 'android' ? database.origin.replace(/127\.0\.0\.1|localhost/, '10.0.2.2') : database.origin;
    return database.rest(path, query, origin).href;
  };
}

const platforms = options.agents.split(',').filter(Boolean);
/** A listener that hangs on its way out must not keep the cleanup from running. */
const STOP_LIMIT = 45_000;

/** Set once the run may have changed something: every way out goes through it. */
let closeRun = null;

/** `orLater` also counts the `put` of a stream reopened after a drop, which has a newer generation. */
async function firstPut(agents, generations, label, { orLater = false } = {}) {
  const opened = ({ platform, generation }) => (orLater ? generation >= generations[platform] : generation === generations[platform]);
  const missing = await agents.waitForEach(platforms, (e) => e.what === 'put' && opened(e), 120_000);
  record(`${label}: first put on ${platforms.join(', ')}`, missing.length === 0, { missing });
}

async function expiredToken(client, t0, label) {
  const path = `/users/${client.uid('A')}/meta`;
  const old = await observe(`${label}: GET with the expired token`, client.database.rest(path, { auth: t0.idToken }));
  const fresh = await observe(`${label}: the same GET with a refreshed token`, client.database.rest(path, { auth: client.token('A') }));
  await observeStream(`${label}: stream with the expired token`, client.database.rest(path, { auth: t0.idToken }), { Accept: 'text/event-stream' });
  if (rehearse && !shortExpiry) record(`${label}: not measurable on the emulator, which accepts expired tokens`, true, { old: old.status, fresh: fresh.status });
  else record(`${label}: refused while the refreshed token passes`, old.status === 401 && fresh.status === 200);
}

async function deletedUser(client, auth) {
  const user = await client.sessions.renew('B');
  const path = `/users/${user.uid}`;
  const url = client.database.rest(path, { auth: user.idToken });
  const key = rowKey('classes');
  const write = async (rev) => batch(client, 'B', [upsert(key, { rev })]);
  const before = await observe('user B writes', url, { method: 'PATCH', body: await write(1) });
  const readBefore = await observe('user B reads', url);
  record('B writes and reads its own tree', before.status === 200 && readBefore.status === 200);
  const next = await write(2);
  await auth.remove(user.idToken);
  log('user-deleted', { role: 'B' });
  const read = await observe('deleted user: the same GET', url);
  const patch = await observe('deleted user: the next valid PATCH', url, { method: 'PATCH', body: next });
  const landed = (await client.peek(`${path}/rows/${key}`))?.rev === 2;
  record('recorded what the token of a deleted user still does', true, { get: read.status, patch: patch.status, landed });
}

async function run() {
  checkShortExpiry(options);
  const settings = await connection();
  const unsealed = target({ url: settings.url, project: settings.project, rehearse });
  const gate = seal();
  const database = gate.database(unsealed);
  const makeUser = gate.changing(createUser);
  await mkdir(settings.stateDirectory, { recursive: true });
  const store = userStore(join(settings.stateDirectory, 's0-users.json'));
  const markerPath = join(settings.stateDirectory, 's0-run-marker.json');
  const auth = authApi({ apiKey: settings.apiKey, base: settings.authBase });
  const tidy = () => cleanup({ database: unsealed, auth, store, markerPath });

  if (options.cleanup) return (await tidy()).length === 0;

  await checkInputs({ rehearse, platforms, options });
  const rules = await committedRules();
  const stored = await store.read();
  if ((await readMarker(markerPath)) || Object.keys(stored.users).length) throw new Error('An earlier run left its state: run --cleanup first');
  if (stored.created + ROLES.length > USER_LIMIT) throw new Error(`${stored.created} users were made already, the limit is ${USER_LIMIT}`);
  if ((await database.get('/')) !== null) throw new Error('The instance is not empty: nothing is written and nothing is wiped');

  let agents = null;
  let changed = false;
  let closing = null;
  const close = () => {
    closing ??= (async () => {
      await gate.close();
      if (agents) {
        const stopped = agents.stop().catch((error) => log('agents', { error: describeError(error) }));
        await Promise.race([stopped, sleep(STOP_LIMIT)]);
      }
      return changed ? tidy() : [];
    })();
    return closing;
  };
  closeRun = close;
  for (const signal of ['SIGINT', 'SIGTERM', 'SIGHUP']) {
    process.on(signal, () => {
      log('signal', { signal });
      close().finally(() => process.exit(130));
    });
  }

  try {
    if (platforms.length) {
      log('phase', { name: 'every listener reaches the instance, before anything is changed' });
      agents = await startAgents({ names: platforms, webDist: options['web-dist'], jvmLibs: options['jvm-libs'], androidSerial: options['android-serial'] });
      await reachInstance(agents, platforms, urlFor(database, '/config/sync'));
      record(`every listener reaches the instance: ${platforms.join(', ')}`, true);
    }

    changed = true;
    await writeFile(markerPath, JSON.stringify({ instance: database.instance, emptyAtStart: true, startedAt: new Date().toISOString() }));
    await database.deploy(rules.unmodified);
    const sessions = userSessions(auth);
    for (const role of ROLES) sessions.set(role, await makeUser(auth, store, role));
    const t0 = { ...sessions.get('A') };
    const client = { ...realClient({ database, sessions }), sessions, database };
    await client.seed('/config', {
      sync: { pushEnabled: true, minWriteSchema: 1, minReadSchema: 1 },
      sharing: { enabled: true, anonymousEnabled: true },
    });
    // An admin read that answered `null` for everything would make both emptiness checks worthless.
    if ((await database.get('/config/sync/pushEnabled')) !== true) throw new Error('The admin read does not see what was just written');
    const meta = `/users/${client.uid('A')}/meta`;
    const listenWith = (token) => urlFor(database, meta, { auth: token });

    let anonymous;
    await phase('unmodified rules: anonymous refusals', async () => {
      anonymous = await runCases(client, 'unmodified');
    });
    await phase('401 bodies', async () => {
      await observe('401: no token', database.rest(meta));
      await observe('401: malformed token', database.rest(meta, { auth: 'not-a-token' }));
      await observe('401: valid token refused by a rule', database.rest(meta, { auth: client.token('A') }));
      await observeStream('401 on a stream: no token', database.rest(meta), { Accept: 'text/event-stream' });
      await observeStream('401 on a stream: refused by a rule', database.rest(meta, { auth: client.token('A') }), { Accept: 'text/event-stream' });
    });

    await database.deploy(rules.adapted);
    await phase('adapted: the identical anonymous requests', async () => {
      const twin = cases.find((testCase) => testCase.adaptedTwin);
      const results = await twin.adaptedTwin(client, anonymous.get(twin.name));
      record('adapted: the identical anonymous requests are accepted', results.every((r) => r.status === r.expected), { results: brief(results) });
    });
    await phase('adapted rules: protocol and sharing', () => runCases(client, 'adapted'));
    await phase('401: stale rev', async () => {
      const user = `/users/${client.uid('A')}`;
      const key = rowKey('classes');
      const first = await client.send('PATCH', user, { token: client.token('A'), body: await batch(client, 'A', [upsert(key)]) });
      const again = await batch(client, 'A', [upsert(key, { rev: 1 })]);
      const stale = await observe('401: stale rev', database.rest(user, { auth: client.token('A') }), { method: 'PATCH', body: again });
      record('a row is refused when its rev is written again', first.status === 200 && stale.status === 401);
    });
    await phase('stream headers', () => headerChecks(database.rest(meta, { auth: client.token('A') })));

    const runs = [];
    for (const number of [1, 2, 3]) {
      await phase(`timestamps against commits, run ${number}`, async () => {
        runs.push(await timestampRun({ client, run: number, detect: rehearse && number === 1 }));
      });
    }
    record('three counting runs, no row missed, largest inversion below 5 s',
      runs.length === 3 && runs.every((r) => r.counts && r.missed === 0 && r.largestInversion < 5_000));
    if (rehearse) record('the detector reports a row planted behind the cursor', runs[0]?.detectorReportedPlantedRow === true);

    let reconnected = null;
    if (agents) {
      log('phase', { name: 'streams of desktop, web and Android' });
      const generations = agents.connect(listenWith(t0.idToken));
      reconnected = keepListening({
        agents,
        oldUrl: listenWith(t0.idToken),
        expiresAt: t0.expiresAt,
        freshStream: async () => {
          const user = await sessions.renew('A');
          return { urlFor: listenWith(user.idToken), expiresAt: user.expiresAt };
        },
      });
      // A listener that misses it is a failed check: there is no second run to get the later measurements in.
      await firstPut(agents, generations, 'token T0', { orLater: true });
    }

    if (!rehearse || shortExpiry) {
      if (shortExpiry) expireSoon(t0);
      // Each measurement on its own: a failure of one must not lose those after it.
      await phase('expiry: ring the doorbell', async () => {
        const { status } = await client.send('PATCH', meta, { token: client.token('A'), body: { lastWrite: NOW } });
        record('the doorbell rings before the wait', status === 200, { status });
      });
      log('waiting', { until: new Date(t0.expiresAt).toISOString() });
      await sleep(Math.max(0, t0.expiresAt + minute - Date.now()));
      await phase('expiry + 1 min', async () => {
        await sessions.freshen('A');
        await expiredToken(client, t0, 'expiry + 1 min');
      });
      if (shortExpiry) await revokeSynthetically(agents, platforms);
      await phase('auth_revoked', async () => {
        const revoked = await agents.waitForEach(platforms, (e) => e.what === 'auth_revoked', 5 * 60_000);
        record('auth_revoked arrives on every listener', revoked.length === 0, { missing: revoked });
      });
      await phase('reconnect', async () => {
        // Long enough for every reopen of a stream that keeps dropping.
        const missing = await agents.waitForEach(platforms, reconnected, 4 * 60_000);
        record('reconnect with a refreshed token gets put', missing.length === 0, { missing });
      });
      await sleep(Math.max(0, t0.expiresAt + 5 * minute - Date.now()));
      await phase('expiry + 5 min', async () => {
        await sessions.freshen('A');
        await expiredToken(client, t0, 'expiry + 5 min');
      });
    } else {
      await phase('expiry of T0 (skipped in a rehearsal)', () => expiredToken(client, t0, 'expiry'));
    }

    await phase('token of a deleted user', () => deletedUser(client, auth));

    await phase('redeploy under open streams', async () => {
      if (agents) {
        const user = await sessions.renew('A');
        await firstPut(agents, agents.connect(listenWith(user.idToken)), 'new streams');
      }
      const from = Date.now();
      await database.deploy(rules.unmodified);
      if (agents) {
        const missing = await agents.waitForEach(platforms, (e) => e.at >= from && e.what === 'cancel', 90_000);
        record('a redeploy cancels the open streams', missing.length === 0, { missing });
      }
    });
  } finally {
    const failures = await close();
    record('cleanup', failures.length === 0, { failures });
  }
  const failed = outcome.filter((entry) => !entry.passed).map((entry) => entry.name);
  log('summary', { checks: outcome.length, failed });
  return failed.length === 0;
}

if (options.out) logTo(options.out);
const fail = async (error) => {
  log('aborted', { error: describeError(error) });
  try {
    await closeRun?.();
  } finally {
    process.exit(1);
  }
};
process.on('uncaughtException', fail);
process.on('unhandledRejection', fail);
run().then((passed) => process.exit(passed ? 0 : 1), fail);
