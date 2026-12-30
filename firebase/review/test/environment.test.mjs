import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { after, describe, test } from 'node:test';
import { environmentFrom, environmentOf, instanceNameOf, requireDatabaseOf, shownDatabase, testAccounts } from '../environment.mjs';
import { Stop } from '../stop.mjs';

const cases = JSON.parse(readFileSync(new URL('../../database-addresses.json', import.meta.url), 'utf8'));

describe('environment', () => {
  const folder = mkdtempSync(join(tmpdir(), 'environment-test-'));
  after(() => rmSync(folder, { recursive: true, force: true }));

  test('an address belongs to development, to production or to neither', () => {
    for (const [expected, addresses] of Object.entries(cases)) {
      assert.ok(addresses.length > 0);
      for (const address of addresses) assert.equal(environmentOf(address) ?? 'neither', expected, address);
    }
  });

  test('a database is required to be of the environment, and the message names only the variable', () => {
    for (const environment of ['development', 'production']) {
      for (const [kind, addresses] of Object.entries(cases)) {
        for (const address of addresses) {
          const required = () => requireDatabaseOf(environment, address, 'DEMO_URL');
          if (kind === environment) required();
          else assert.throws(required, (error) => error instanceof Stop && error.message.includes('DEMO_URL') && !/demo-|ejemplo|nonsense/.test(error.message), `${environment} ${address}`);
        }
      }
    }
    for (const environment of [undefined, null, 'Production', 'toString']) {
      assert.throws(() => requireDatabaseOf(environment, cases.production[0], 'DEMO_URL'), /A real database needs "--env/);
    }
  });

  test('only a Firebase address has an instance', () => {
    assert.equal(instanceNameOf('https://demo-x-test.europe-west1.firebasedatabase.app/'), 'demo-x-test');
    assert.equal(instanceNameOf('https://demo-x.firebaseio.com'), 'demo-x');
    for (const address of ['https://ejemplo.invalid/', 'https://127.0.0.1/', 'https://demo-test.firebasedatabase.app', ...cases.neither]) {
      assert.equal(instanceNameOf(address), null, address);
    }
  });

  test('production stands out in what is shown', () => {
    assert.equal(shownDatabase('https://demo-x.firebaseio.com'), 'PRODUCTION https://demo-x.firebaseio.com');
    assert.equal(shownDatabase('https://demo-x-test.firebaseio.com'), 'development https://demo-x-test.firebaseio.com');
  });

  test('--env is taken out of the arguments, wherever it stands', () => {
    assert.deepEqual(environmentFrom(['--env', 'production', 'copy']), { environment: 'production', rest: ['copy'] });
    assert.deepEqual(environmentFrom(['run', 'f', '--env', 'development', '--again']), { environment: 'development', rest: ['run', 'f', '--again'] });
    assert.deepEqual(environmentFrom(['run', 'f']), { environment: undefined, rest: ['run', 'f'] });
    for (const args of [
      ['--env'], ['copy', '--env', ''], ['--env', 'copy'], ['--env', 'Production'], ['--env', 'toString'],
      ['--env', 'development', '--env', 'development'], ['--env', 'development', '--env', 'production'],
    ]) assert.throws(() => environmentFrom(args), (error) => error instanceof Stop && /once/.test(error.message), args.join(' '));
  });

  const write = (config, text) => {
    const file = join(config, 'development', 'environment.properties');
    mkdirSync(dirname(file), { recursive: true });
    writeFileSync(file, text);
  };
  const listed = (text) => {
    write(folder, text);
    return [...testAccounts({ GRADINGSCALE_CONFIG_DIR: folder })];
  };

  test('the test accounts are emails in lower case and uids', () => {
    assert.deepEqual(
      listed('# GRADINGSCALE_TEST_ACCOUNTS=no@example.com\nGRADINGSCALE_BASE_URL=https://ejemplo.invalid/\nGRADINGSCALE_TEST_ACCOUNTS = Ada@Example.com , ,aBcD1 \r\nOTHER=x\n'),
      ['ada@example.com', 'aBcD1'],
    );
    assert.deepEqual(listed('GRADINGSCALE_TEST_ACCOUNTS=a@example.com\nGRADINGSCALE_TEST_ACCOUNTS=b@example.com\n'), ['b@example.com']);
  });

  test('without a list no account is a test account', () => {
    for (const text of ['', 'GRADINGSCALE_TEST_ACCOUNTS=', 'GRADINGSCALE_TEST_ACCOUNTS= , ', 'MY_GRADINGSCALE_TEST_ACCOUNTS=a@example.com']) {
      assert.deepEqual(listed(text), [], text);
    }
    assert.equal(testAccounts({ GRADINGSCALE_CONFIG_DIR: join(folder, 'missing') }).size, 0);
  });

  test('the list is in the home folder unless another folder is named', () => {
    const home = join(folder, 'home');
    write(join(home, '.config', 'gradingscale2'), 'GRADINGSCALE_TEST_ACCOUNTS=home@example.com');

    for (const env of [{}, { GRADINGSCALE_CONFIG_DIR: '' }]) assert.deepEqual([...testAccounts(env, home)], ['home@example.com']);
  });

  test('a list that cannot be read ends the run', () => {
    const broken = join(folder, 'broken');
    mkdirSync(join(broken, 'development', 'environment.properties'), { recursive: true });

    assert.throws(() => testAccounts({ GRADINGSCALE_CONFIG_DIR: broken }), (error) => error instanceof Stop && /EISDIR/.test(error.message));
  });
});
