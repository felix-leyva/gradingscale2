import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { mkdirSync, mkdtempSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, before, beforeEach, describe, test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { getAuth } from 'firebase-admin/auth';
import { emulatorClient, loadRules } from '../../test/support/emulator.mjs';
import { codeOf, published, publication, report, reportPerson, share, SHARED } from '../../test/support/sharing.mjs';
import { argumentsFrom, commands, targetsFrom } from '../account.mjs';
import { ROWS_PER_WRITE } from '../accountData.mjs';
import { connect, targetFrom } from '../database.mjs';
import { confirmBoth } from '../restore.mjs';
import { emulator } from './support.mjs';

const authEmulator = process.env.FIREBASE_AUTH_EMULATOR_HOST;
if (!authEmulator) throw new Error('These tests delete sign-ins: run them under the sign-in emulator only.');

const PROJECT = 'demo-gradingscale';
const NAMES = /Ada Example|Essay|Class 9b|Other Pupil|teacher@example/;
const script = fileURLToPath(new URL('../account.mjs', import.meta.url));
const repository = fileURLToPath(new URL('../../../', import.meta.url));

const row = (c, name) => ({ c, v: { id: name, name } });
/** Rows as the server holds them, one of them a tombstone. */
const tree = (name) => ({
  meta: { epoch: 1, devices: { phone: { name: 'Demo phone', kind: 'phone', lastSeen: 1 } }, terms: { v: 1, at: 4 } },
  rows: {
    'classes~k': row('classes', 'Class 9b'),
    'students~s1': row('students', name),
    'students~s2': row('students', 'Other Pupil'),
    'students~s3': { c: 'students', deletedAt: 2 },
  },
});

describe('account copy and deletion', () => {
  const namespace = 'demo-gradingscale-account';
  const env = {
    FIREBASE_DATABASE_EMULATOR_HOST: emulator,
    FIREBASE_AUTH_EMULATOR_HOST: authEmulator,
    ACCOUNT_DATABASE_URL: `http://${emulator}?ns=${namespace}`,
    GCLOUD_PROJECT: PROJECT,
  };
  const client = emulatorClient(namespace, randomBytes(4).toString('hex'));
  const [uid, other] = [client.uid('A'), client.uid('B')];
  const files = mkdtempSync(join(tmpdir(), 'account-test-'));
  const email = 'teacher@example.com';
  let connection;
  let auth;

  const peek = (path) => client.peek(path);
  const shared = (path) => client.peek(`${SHARED}/${path}`);
  const signIn = () => auth.getUser(uid).then(() => true, () => false);
  const everything = async () => [await peek('/'), await signIn()];

  before(async () => {
    await loadRules(namespace);
    connection = connect(targetFrom(env, 'ACCOUNT_DATABASE_URL'), null, { projectId: PROJECT });
    auth = getAuth(connection.app);
  });
  beforeEach(async () => {
    const cleared = await fetch(`http://${authEmulator}/emulator/v1/projects/${PROJECT}/accounts`, { method: 'DELETE' });
    assert.equal(cleared.status, 200);
    for (const path of ['/shared', '/users', '/accountState', '/maintenance', '/banned']) await client.seed(path, null);
    await client.seed('/config', { sharing: { enabled: true, anonymousEnabled: true } });
    await auth.createUser({ uid: other, email: 'colleague@example.com', password: 'password-1' });
    await auth.createUser({ uid, email, password: 'password-1' });
    await client.seed(`/users/${other}`, tree('Colleague Pupil'));
    await client.seed(`/users/${uid}`, tree('Ada Example'));
  });
  after(() => {
    rmSync(files, { recursive: true, force: true });
    return connection.close();
  });

  /** One run with prepared answers; `said` is what a person would have seen. */
  const run = async (command, options, answers = [namespace, uid], by = auth) => {
    const said = [];
    const ask = async () => answers.shift() ?? null;
    const session = { db: connection.db, auth: by, say: (line) => said.push(line), confirm: confirmBoth(namespace, ask) };
    await commands[command](session, options);
    return said.join('\n');
  };
  const remove = (more = {}, ...rest) => run('delete', { who: email, removeShares: true, ...more }, ...rest);

  /** The colleague's item first; then one with reports, one the own list misses and one held by the review. */
  const shares = async () => {
    const theirs = await published(client, 'B');
    const reported = await published(client, 'A');
    const unlisted = await published(client, 'A', { mine: false });
    const held = await published(client, 'A');
    await report(client, 'B', reported);
    await reportPerson(client, 'B', reported, { by: codeOf(client, 'A') });
    await client.seed(`${SHARED}/owners/${held}`, `!review!${uid}`);
    return { theirs, own: [reported, unlisted, held] };
  };

  test('arguments', () => {
    assert.deepEqual(argumentsFrom(['copy', 'a@b.c', 'out.json']), { command: 'copy', options: { who: 'a@b.c', file: 'out.json' } });
    assert.deepEqual(argumentsFrom(['delete', 'u', '--keep-shares']), { command: 'delete', options: { who: 'u', removeShares: false } });
    for (const args of [[], ['copy', 'u'], ['delete', 'u'], ['delete', 'u', '--force'], ['copy', 'u', '--keep-shares'], ['wipe', 'u', 'x'], ['delete', 'u', '--keep-shares', 'x']]) {
      assert.throws(() => argumentsFrom(args), /Usage: node account/, args.join(' '));
    }
  });

  test('both emulators or none', () => {
    for (const missing of ['FIREBASE_DATABASE_EMULATOR_HOST', 'FIREBASE_AUTH_EMULATOR_HOST']) {
      const partly = { ...env, [missing]: undefined, ACCOUNT_DATABASE_URL: missing === 'FIREBASE_DATABASE_EMULATOR_HOST' ? 'https://demo.firebaseio.com' : env.ACCOUNT_DATABASE_URL, GOOGLE_APPLICATION_CREDENTIALS: script };
      assert.throws(() => targetsFrom(partly), /Set both|inside the repository/, missing);
    }
    assert.throws(() => targetsFrom({ ...env, FIREBASE_AUTH_EMULATOR_HOST: 'example.com:9099' }), /not on this computer/);
  });

  test('a real database has to be the one of the accounts', () => {
    const real = (url) => targetsFrom({ ACCOUNT_DATABASE_URL: url, GOOGLE_APPLICATION_CREDENTIALS: outside }, 'production');
    const outside = join(files, 'key.json');
    writeFileSync(outside, '{}');
    assert.equal(real('https://demo-new.europe-west1.firebasedatabase.app').name, 'demo-new');
    for (const url of ['https://demo-old.firebaseio.com', 'https://demo-new.asia-southeast1.firebasedatabase.app']) {
      assert.throws(() => real(url), /has to end in \.europe-west1/, url);
    }
    const development = 'https://demo-new-test.europe-west1.firebasedatabase.app';
    const inDevelopment = (url) => targetsFrom({ ACCOUNT_DATABASE_URL: url, GOOGLE_APPLICATION_CREDENTIALS: outside }, 'development');
    assert.equal(inDevelopment(development).name, 'demo-new-test');
    assert.throws(() => real(development), /names a development database/);
    assert.throws(() => inDevelopment('https://demo-new.europe-west1.firebasedatabase.app'), /names a production database/);
  });

  test('a copy holds the account and nothing of another', async () => {
    const { own, theirs } = await shares();
    const file = join(files, 'copy.json');
    await client.seed(`/banned/${uid}`, true);
    await client.seed(`/maintenance/restored/${uid}`, { fileHash: 'x', epoch: 2, at: 1 });
    // As Google leaves it: the app removes the account's own name, the provider's entry keeps one.
    const google = { providerId: 'google.com', uid: 'google-1', email, displayName: 'A. Teacher' };
    await auth.updateUser(uid, { providerToLink: google });

    const said = await run('copy', { who: email, file });

    const copy = JSON.parse(readFileSync(file, 'utf8'));
    assert.deepEqual([copy.uid, copy.signIn.email, copy.signIn.displayName], [uid, email, null]);
    assert.deepEqual(copy.signIn.providers.map((provider) => provider.providerId).sort(), ['google.com', 'password']);
    assert.equal(copy.sync.rows['students~s1'].v.name, 'Ada Example');
    assert.deepEqual(copy.sync.meta.terms, { v: 1, at: 4 });
    assert.deepEqual(Object.keys(copy.sharing.items).sort(), [...own].sort());
    assert.equal(copy.sharing.sharerCode, codeOf(client, 'A'));
    assert.deepEqual([copy.sharing.ban, copy.restored.epoch, typeof copy.sharing.lastPublication.at], [true, 2, 'number']);
    // The emulator keeps no picture for a linked provider, so only its field is there.
    assert.deepEqual(copy.signIn.providers.find((provider) => provider.providerId === 'google.com'), { ...google, photoURL: null });
    assert.doesNotMatch(readFileSync(file, 'utf8'), new RegExp(`Colleague|${theirs}`));
    assert.equal(statSync(file).mode & 0o777, 0o600);
    assert.match(said, /classes 1, students 2\. Devices: 1\. Accepted terms for students' data: yes\. Shared items: 3/);
    assert.doesNotMatch(said, NAMES);
  });

  test('tells when the terms for students\' data were not accepted', async () => {
    await client.seed(`/users/${uid}/meta/terms`, null);

    assert.match(await run('copy', { who: uid, file: join(files, 'no-terms.json') }), /Accepted terms for students' data: no\./);
  });

  test('a copy never replaces a file, never lands in the repository and needs an account', async () => {
    const file = join(files, 'twice.json');
    await run('copy', { who: uid, file });
    await assert.rejects(run('copy', { who: uid, file }), /was not written: EEXIST/);
    await assert.rejects(run('copy', { who: uid, file: join(repository, 'copy.json') }), /inside the repository/);
    await assert.rejects(run('copy', { who: 'nobody', file: join(files, 'none.json') }), /Nothing is stored/);
    await assert.rejects(run('copy', { who: 'nobody@example.com', file }), /No account signs in/);
    const before = await everything();
    await assert.rejects(remove({ who: 'nobody' }, [namespace, 'nobody']), /check the uid/);
    assert.deepEqual(await everything(), before);
  });

  test('deletes nothing until the database name and the uid were typed', async () => {
    await shares();
    const before = await everything();
    for (const answers of [[], ['wrong'], [namespace], [namespace, other]]) {
      await assert.rejects(remove({}, answers), /Nothing was written/);
    }
    assert.deepEqual(await everything(), before);
  });

  test('deletes the account and its shares, and only those', async () => {
    const { own, theirs } = await shares();
    const colleague = await peek(`/users/${other}`);
    await client.seed(`/maintenance/restored/${uid}`, { fileHash: 'x', epoch: 2, at: 1 });

    const said = await remove();

    assert.equal(await signIn(), false);
    assert.equal(await peek(`/users/${uid}`), null);
    assert.equal(typeof (await peek(`/accountState/${uid}/deleting`)), 'number');
    assert.equal(await shared(`terms/${uid}`), null);
    assert.equal(await shared(`publishers/${uid}`), null);
    assert.equal(await shared(`publisherUids/${codeOf(client, 'A')}`), 'retired');
    assert.equal(await shared(`byOwner/${uid}`), null);
    assert.equal(await peek(`/maintenance/restored/${uid}`), null);
    for (const id of own) {
      for (const path of ['items', 'index/rubrics', 'owners', 'reports', 'personReports']) assert.equal(await shared(`${path}/${id}`), null, `${path}/${id}`);
    }
    assert.notEqual(await shared(`items/${theirs}`), null);
    assert.notEqual(await shared(`index/rubrics/${theirs}`), null);
    assert.equal(await shared(`terms/${other}`).then((terms) => terms.v), 1);
    assert.deepEqual(await peek(`/users/${other}`), colleague);
    assert.equal((await auth.getUser(other)).uid, other);
    assert.match(said, /Removed 3 shared items\./);
    assert.doesNotMatch(said, NAMES);
    // The marker keeps a device which still holds the sign-in from publishing again.
    const late = await share(client, 'A', await publication(client, 'A', { rulesVersion: null }));
    assert.equal(late.status, 401);
  });

  test('removes more rows than one write holds', async () => {
    const many = Object.fromEntries(Array.from({ length: ROWS_PER_WRITE * 2 + 1 }, (_, index) => [`students~n${index}`, row('students', `n${index}`)]));
    await client.seed(`/users/${uid}/rows`, many);
    const writes = [];
    const tapped = { ref: (path) => {
      const ref = path === undefined ? connection.db.ref() : connection.db.ref(path);
      return { get: () => ref.get(), update: (values) => (writes.push(Object.keys(values).length), ref.update(values)) };
    } };

    await commands.delete({ db: tapped, auth, say: () => {}, confirm: async () => {} }, { who: email, removeShares: true });

    assert.equal(await peek(`/users/${uid}`), null);
    // The mark, the own list of shares, the rows in three parts, the rest.
    assert.deepEqual(writes, [1, 1, ROWS_PER_WRITE, ROWS_PER_WRITE, 1, 3]);
  });

  test('keeps the shares when the teacher wants that', async () => {
    const id = await published(client, 'A');

    await remove({ removeShares: false });

    assert.notEqual(await shared(`items/${id}`), null);
    assert.equal(await shared(`owners/${id}`), uid);
    assert.equal(await shared(`publisherUids/${codeOf(client, 'A')}`), 'retired');
    assert.equal(await peek(`/users/${uid}`), null);
  });

  test('a run that stopped before the sign-in can be repeated', async () => {
    await published(client, 'A');
    const broken = { getUser: (id) => auth.getUser(id), getUserByEmail: (address) => auth.getUserByEmail(address), deleteUser: () => Promise.reject(new Error('stopped')) };
    await assert.rejects(remove({}, [namespace, uid], broken), /stopped/);
    const marker = await peek(`/accountState/${uid}`);
    assert.equal(await signIn(), true);

    await remove();

    assert.equal(await signIn(), false);
    assert.deepEqual(await peek(`/accountState/${uid}`), marker);
  });

  test('clears what is left of a sign-in that is already gone', async () => {
    await auth.deleteUser(uid);

    const said = await remove({ who: uid });

    assert.equal(await peek(`/users/${uid}`), null);
    assert.match(said, /There was no sign-in to delete/);
  });

  test('waits for an unfinished restore of the same account', async () => {
    await client.seed('/maintenance/restore', { uid, fileHash: 'x', phase: 'writing', pushEnabledBefore: 'true' });
    const before = await everything();

    await assert.rejects(remove(), /restore of this account is not finished/);

    assert.deepEqual(await everything(), before);
  });

  /** The real program; each answer is typed when a question is there, then the input ends. */
  const cli = (args, answers = [], variables = env) => new Promise((resolve) => {
    const left = [...answers];
    const child = spawn(process.execPath, [script, ...args], { env: { PATH: process.env.PATH, ...variables }, timeout: 20_000 });
    let out = '';
    let err = '';
    child.stdout.on('data', (chunk) => {
      out += chunk;
      if (!out.endsWith('> ')) return;
      if (left.length > 0) child.stdin.write(`${left.shift()}\n`);
      else child.stdin.end();
    });
    child.stderr.on('data', (chunk) => (err += chunk));
    child.on('close', (code) => resolve({ code, out, err }));
  });

  test('the program asks and then deletes', async () => {
    const { code, out, err } = await cli(['delete', email, '--remove-shares'], [namespace, uid]);

    assert.equal(code, 0, err);
    assert.match(out, /EMULATOR/);
    assert.match(out, /Done\./);
    assert.doesNotMatch(out + err, NAMES);
    assert.equal(await signIn(), false);
  });

  test('a production run does not take an emulator', async () => {
    const before = await everything();

    const { code, err } = await cli(['delete', email, '--remove-shares', '--env', 'production'], [namespace, uid]);

    assert.equal(code, 1);
    assert.match(err, /needs the real database/);
    assert.deepEqual(await everything(), before);
  });

  describe('a development run', () => {
    const deletion = (who, list) => {
      const folder = mkdtempSync(join(files, 'config-'));
      mkdirSync(join(folder, 'development'));
      if (list !== undefined) writeFileSync(join(folder, 'development', 'environment.properties'), `GRADINGSCALE_TEST_ACCOUNTS=${list}\n`);
      const variables = { ...env, GRADINGSCALE_CONFIG_DIR: folder };
      return cli(['delete', who, '--remove-shares', '--env', 'development'], [namespace, uid], variables);
    };

    test('deletes no sign-in that is not on the list, found by address or by uid', async () => {
      await shares();
      const before = await everything();

      for (const [who, list] of [[email, undefined], [email, ''], [uid, `colleague@example.com,${other}`], [email, `other-${email}`]]) {
        const { code, out, err } = await deletion(who, list);
        assert.equal(code, 1);
        assert.match(err, /deletes only test accounts.*Nothing was written/);
        assert.doesNotMatch(err, /half done/);
        assert.doesNotMatch(out + err, NAMES);
      }
      assert.deepEqual(await everything(), before);
    });

    for (const [how, list] of [['its address', ` colleague@example.com , ${email.toUpperCase()} `], ['its uid', `colleague@example.com,${uid}`]]) {
      test(`deletes a sign-in listed by ${how}`, async () => {
        const { code, err } = await deletion(email, list);

        assert.equal(code, 0, err);
        assert.equal(await signIn(), false);
        assert.equal(await peek(`/users/${uid}`), null);
      });
    }

    test('clears data without a sign-in, which nobody can lose', async () => {
      await auth.deleteUser(uid);

      const { code, err } = await deletion(uid, '');

      assert.equal(code, 0, err);
      assert.equal(await peek(`/users/${uid}`), null);
    });
  });
});
