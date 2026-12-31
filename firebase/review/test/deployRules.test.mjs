import assert from 'node:assert/strict';
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { describe, test } from 'node:test';
import { main } from '../deployRules.mjs';
import { Stop } from '../stop.mjs';

const committed = readFileSync(new URL('../../database.rules.json', import.meta.url), 'utf8');
const DEVELOPMENT = { RULES_DATABASE_URL: 'https://demo-x-test.europe-west1.firebasedatabase.app/', RULES_PROJECT: 'demo-project' };
const PRODUCTION = { ...DEVELOPMENT, RULES_DATABASE_URL: 'https://demo-x-eu.europe-west1.firebasedatabase.app' };

/** One run with prepared answers; `ran` is what the Firebase command line would have got. */
async function deploy(args, env, { answers = [], exitCode = 0 } = {}) {
  const [said, asked, ran] = [[], [], []];
  const io = {
    say: (text) => said.push(text),
    ask: async (prompt) => (asked.push(prompt), answers.shift() ?? null),
  };
  const run = (command, given, folder) => {
    const files = Object.fromEntries(readdirSync(folder).map((name) => [name, readFileSync(join(folder, name), 'utf8')]));
    ran.push({ command, args: given, folder, files });
    return exitCode;
  };
  const outcome = await main(args, env, io, run).then((published) => ({ published }), (error) => ({ error }));
  return { ...outcome, said: said.join('\n'), asked, ran };
}

describe('deploy of the rules', () => {
  test('publishes the committed rules to exactly the named database', async () => {
    const { published, asked, ran, said } = await deploy(['--env', 'development'], DEVELOPMENT);

    assert.equal(published, true);
    assert.deepEqual(asked, []);
    assert.equal(ran.length, 1);
    const [{ command, args, folder, files }] = ran;
    assert.equal(command, 'npx');
    assert.deepEqual(args, ['--yes', 'firebase-tools@15.11.0', 'deploy', '--only', 'database', '--project', 'demo-project']);
    assert.deepEqual(Object.keys(files).sort(), ['database.rules.json', 'firebase.json']);
    assert.deepEqual(JSON.parse(files['firebase.json']), { database: [{ instance: 'demo-x-test', rules: 'database.rules.json' }] });
    assert.equal(files['database.rules.json'], committed);
    assert.equal(existsSync(folder), false);
    assert.match(said, /^Target: development https:\/\/demo-x-test\./);
  });

  test('production needs the typed name of the database', async () => {
    for (const answers of [[], ['y'], ['demo-x'], ['demo-project']]) {
      const { error, ran } = await deploy(['--env', 'production'], PRODUCTION, { answers });
      assert.ok(error instanceof Stop);
      assert.deepEqual(ran, []);
    }

    const { published, ran, said } = await deploy(['--env', 'production'], PRODUCTION, { answers: ['demo-x-eu'] });
    assert.equal(published, true);
    assert.equal(JSON.parse(ran[0].files['firebase.json']).database[0].instance, 'demo-x-eu');
    assert.match(said, /^Target: PRODUCTION https:\/\/demo-x-eu\./);
  });

  test('--check shows what would run and runs nothing', async () => {
    const { published, asked, ran, said } = await deploy(['--check', '--env', 'production'], PRODUCTION);

    assert.equal(published, true);
    assert.deepEqual([asked, ran], [[], []]);
    assert.match(said, /"instance":"demo-x-eu"/);
    assert.match(said, /--project demo-project/);
    assert.match(said, /nothing was deployed/);
  });

  test('a failed deploy is not a success and leaves no folder', async () => {
    const { published, ran, said } = await deploy(['--env', 'development'], DEVELOPMENT, { exitCode: 2 });

    assert.equal(published, false);
    assert.match(said, /The deploy failed/);
    assert.equal(existsSync(ran[0].folder), false);
  });

  test('the default database is refused, with and without --check', async () => {
    const europe = 'europe-west1.firebasedatabase.app';
    for (const [host, project, environment = 'production'] of [
      ['demo-project.firebaseio.com', 'demo-project'],
      ['demo-project-default-rtdb.firebaseio.com', 'demo-project'],
      // Only the name tells: the Firebase command line would find the default database by it.
      [`demo-project.${europe}`, 'demo-project'],
      [`demo-project-default-rtdb.${europe}`, 'demo-project'],
      [`demo-other-default-rtdb.${europe}`, 'demo-project'],
      [`demo-x-test.${europe}`, 'demo-x-test', 'development'],
      // Only the host tells.
      ['demo-x-eu.firebaseio.com', 'demo-project'],
      ['demo-x-eu.asia-southeast1.firebasedatabase.app', 'demo-project'],
    ]) {
      for (const check of [[], ['--check']]) {
        const env = { RULES_DATABASE_URL: `https://${host}`, RULES_PROJECT: project };
        const { error, asked, ran, said } = await deploy(['--env', environment, ...check], env, { answers: [host.split('.')[0]] });

        assert.ok(error instanceof Stop, `${host} ${check}`);
        assert.match(error.message, /^RULES_DATABASE_URL .*default database serves the released old app.*Nothing was deployed\.$/);
        assert.ok(!error.message.includes(host), error.message);
        assert.deepEqual([asked, ran, said], [[], [], ''], host);
      }
    }
  });

  test('names near those of the default database still pass', async () => {
    for (const [name, environment] of [
      ['demo-project-eu', 'production'],
      ['demo-project-test', 'development'],
      ['demo-default-rtdb-eu', 'production'],
    ]) {
      const env = { ...PRODUCTION, RULES_DATABASE_URL: `https://${name}.europe-west1.firebasedatabase.app` };
      const { published, ran } = await deploy(['--env', environment], env, { answers: [name] });

      assert.equal(published, true, name);
      assert.equal(JSON.parse(ran[0].files['firebase.json']).database[0].instance, name);
    }
  });

  test('anything else is refused before it runs', async () => {
    for (const [args, env, message] of [
      [['--env', 'development'], PRODUCTION, /names a production database/],
      [['--env', 'production'], DEVELOPMENT, /names a development database/],
      [[], DEVELOPMENT, /A real database needs "--env/],
      [['--env', 'development', '--force'], DEVELOPMENT, /Usage: node deployRules/],
      [['--env', 'development', '--check', 'x'], DEVELOPMENT, /Usage: node deployRules/],
      [['--env', 'development'], {}, /RULES_DATABASE_URL has to be/],
      [['--env', 'development'], { ...DEVELOPMENT, RULES_DATABASE_URL: 'http://127.0.0.1:9000/?ns=demo-x' }, /RULES_DATABASE_URL has to be/],
      [['--env', 'development'], { ...DEVELOPMENT, RULES_DATABASE_URL: 'https://ejemplo.invalid/' }, /RULES_DATABASE_URL has to be/],
      [['--env', 'development'], { ...DEVELOPMENT, RULES_PROJECT: '' }, /RULES_PROJECT has to be/],
      [['--env', 'development'], { ...DEVELOPMENT, RULES_PROJECT: '--force' }, /RULES_PROJECT has to be/],
      [['--env', 'development'], { ...DEVELOPMENT, FIREBASE_DATABASE_EMULATOR_HOST: '127.0.0.1:9000' }, /unset it/],
      [['--env', 'development'], { ...DEVELOPMENT, FIREBASE_REALTIME_URL: 'https://demo-x-eu.firebaseio.com' }, /FIREBASE_REALTIME_URL is set.*unset it/],
    ]) {
      const { error, ran } = await deploy(args, env);
      assert.ok(error instanceof Stop, args.join(' '));
      assert.match(error.message, message);
      assert.deepEqual(ran, []);
    }
  });
});
