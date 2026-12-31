import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, before, beforeEach, describe, test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { loadRules, rtdb, seed } from '../../test/support/emulator.mjs';
import { commands, differences, NODES, openSession, targetsFrom } from '../catalogue.mjs';
import { connect } from '../database.mjs';
import { credentialIn } from '../restoreCredential.mjs';
import { confirmation } from '../review.mjs';
import { KEY, LOGIN } from './credentials.mjs';
import { emulator } from './support.mjs';

const SOURCE = 'demo-gradingscale-review-catalogue-source';
const TARGET = 'demo-gradingscale-review-catalogue-target';
const script = fileURLToPath(new URL('../catalogue.mjs', import.meta.url));
const env = {
  FIREBASE_DATABASE_EMULATOR_HOST: emulator,
  CATALOGUE_SOURCE_URL: `http://${emulator}?ns=${SOURCE}`,
  CATALOGUE_TARGET_URL: `http://${emulator}?ns=${TARGET}`,
};

const scale = (name, ...percentages) => ({
  country: 'Germany',
  gradeScaleName: name,
  grades: percentages.map((percentage, index) => ({ gradeName: `${index + 1}`, percentage })),
});

const example = (title, points = 4) => ({ title, criteria: [{ name: 'Content', points }] });

/** A name with `/` is stored one level deeper, as the database reads the `/` as a path. */
const catalogue = () => ({
  countriesAndGrades: { Germany: ['IHK', 'Französisch, Spanisch', 'A/B'], Mexico: ['SEP'] },
  gradeScales: {
    Germany_IHK: scale('IHK', 1.0, 0.95),
    'Germany_Französisch, Spanisch': scale('Französisch, Spanisch', 1.0),
    Germany_A: { B: scale('A/B', 0.95) },
    Mexico_SEP: scale('SEP', 1.0, 0.5),
  },
  exampleRubrics: { v1: { de: { essay: example('Aufsatz'), talk: example('Vortrag') }, en: { essay: example('Essay') } } },
});

const changed = (change) => {
  const data = catalogue();
  change(data);
  return data;
};

const owner = { Authorization: 'Bearer owner' };
const peek = async (namespace, path = '/') => (await rtdb('GET', path, { namespace, headers: owner })).body;

async function fill(namespace, data) {
  for (const [path, value] of Object.entries(data)) await seed(namespace, `/${path}`, value);
}

const committed = () => JSON.parse(readFileSync(new URL('../../database.rules.json', import.meta.url), 'utf8'));

/** Who may read the source in production: the released old app reads the scales without signing in. */
const PRODUCTION_READS = { countriesAndGrades: true, gradeScales: true, exampleRubrics: 'auth != null' };

/** The committed rules with another `.read` on each node of `reads`, or without a rule for it; restored after the test. */
async function otherRules(t, namespace, reads) {
  const { rules } = committed();
  for (const [node, read] of Object.entries(reads)) {
    if (read === undefined) delete rules[node];
    else rules[node] = { '.read': read };
  }
  t.after(() => loadRules(namespace));
  await loadRules(namespace, JSON.stringify({ rules }));
}

const everyNode = (read) => Object.fromEntries(NODES.map((node) => [node, read]));

/** One run with prepared answers; `asked` and `said` are what a person would have seen. */
async function run(command, answers = []) {
  const said = [];
  const asked = [];
  const ask = async (prompt) => {
    asked.push(prompt);
    return answers.shift() ?? null;
  };
  const { session, close } = openSession(command, targetsFrom(env), null);
  try {
    const same = await commands[command]({ ...session, say: (text) => said.push(text), confirm: confirmation(TARGET, ask) });
    return { same, asked, said: said.join('\n') };
  } finally {
    await close();
  }
}

function cli(args, variables = env) {
  return new Promise((resolve) => {
    const child = spawn(process.execPath, [script, ...args], { env: { PATH: process.env.PATH, ...variables }, timeout: 20_000 });
    let out = '';
    let err = '';
    child.stdout.on('data', (chunk) => (out += chunk));
    child.stderr.on('data', (chunk) => (err += chunk));
    child.on('close', (code) => resolve({ code, out, err }));
    child.stdin.end();
  });
}

async function refusesSource(node, value) {
  const target = changed(({ countriesAndGrades }) => (countriesAndGrades.Mexico = ['Other']));
  await seed(SOURCE, '/', null);
  await fill(SOURCE, { ...catalogue(), [node]: value });
  await fill(TARGET, target);

  for (const command of ['copy', 'compare']) {
    await assert.rejects(run(command, [TARGET]), new RegExp(`no entries under ${node}\\. Nothing was written`), command);
    assert.deepEqual(await peek(TARGET), target);
  }
}

describe('catalogue', () => {
  const folder = mkdtempSync(join(tmpdir(), 'catalogue-test-'));
  const key = join(folder, 'key.json');
  writeFileSync(key, '{}');
  const fileOf = (content) => {
    const path = join(folder, 'credentials.json');
    writeFileSync(path, JSON.stringify(content));
    return path;
  };
  after(() => rmSync(folder, { recursive: true, force: true }));
  before(async () => {
    // One after the other: the emulator can spin for ever when several namespaces are created at once.
    await loadRules(SOURCE);
    await loadRules(TARGET);
  });
  beforeEach(async () => {
    await seed(SOURCE, '/', null);
    await seed(TARGET, '/', null);
  });

  test('copy makes both sides the same and touches nothing else', async () => {
    await fill(SOURCE, { ...catalogue(), 'other/a': 1 });
    await fill(TARGET, { 'config/sharing': { enabled: false }, 'shared/v1/items/x': { v: 1 } });
    const source = await peek(SOURCE);

    const { same, asked, said } = await run('copy', [TARGET]);

    assert.equal(same, true);
    assert.equal(asked.length, 1);
    assert.match(said, /^Entries in the source: countriesAndGrades 2, gradeScales 4, exampleRubrics 3$/m);
    assert.match(said, /^Entries in the target: countriesAndGrades 0, gradeScales 0, exampleRubrics 0$/m);
    assert.deepEqual(await peek(TARGET), { ...catalogue(), config: { sharing: { enabled: false } }, shared: { v1: { items: { x: { v: 1 } } } } });
    assert.deepEqual(await peek(SOURCE), source);
    assert.equal(await peek(TARGET, '/gradeScales/Germany_IHK/grades/0/percentage'), 1);
    assert.equal(await peek(TARGET, '/gradeScales/Germany_IHK/grades/1/percentage'), 0.95);
    assert.equal(await peek(TARGET, '/gradeScales/Germany_A/B/gradeScaleName'), 'A/B');
  });

  test('copy shows and replaces what differs', async () => {
    await fill(SOURCE, catalogue());
    await fill(
      TARGET,
      changed(({ gradeScales, exampleRubrics }) => {
        exampleRubrics.v1.de.old = example('Alt');
        gradeScales.Germany_Old = scale('Old', 1.0);
        delete gradeScales.Mexico_SEP;
        gradeScales.Germany_IHK = scale('IHK', 1.0, 0.9);
      }),
    );

    const first = await run('copy', [TARGET]);

    assert.equal(first.same, true);
    assert.match(first.said, /extra {2}"gradeScales\/Germany_Old"/);
    assert.match(first.said, /extra {2}"exampleRubrics\/v1\/de\/old"/);
    assert.match(first.said, /missing {2}"gradeScales\/Mexico_SEP"/);
    assert.match(first.said, /different {2}"gradeScales\/Germany_IHK"/);
    assert.doesNotMatch(first.said, /Französisch/);
    assert.deepEqual(await peek(TARGET), catalogue());

    const second = await run('copy');

    assert.equal(second.same, true);
    assert.deepEqual(second.asked, []);
    assert.match(second.said, /Already the same: nothing was written/);
  });

  test('copy writes nothing without the name', async () => {
    await fill(SOURCE, catalogue());
    await fill(TARGET, { 'gradeScales/Germany_Old': scale('Old', 1.0) });
    const target = await peek(TARGET);

    for (const answers of [['demo-gradingscale'], ['y'], []]) {
      await assert.rejects(run('copy', answers), /Nothing was written/);
      assert.deepEqual(await peek(TARGET), target);
    }
  });

  // The real shape of every node is an object keyed by name; the app reads the list as one.
  for (const [what, value] of [['nothing', null], ['a text', 'IHK'], ['a number', 5], ['a boolean', true], ['a list', ['IHK', 'SEP']]]) {
    test(`copy and compare refuse a source node which holds ${what}`, async () => {
      for (const node of NODES) await refusesSource(node, value);
    });
  }

  test('copy and compare refuse a source without a single example', async () => {
    for (const value of [{ v1: 'text' }, { v1: { de: ['x'] } }]) await refusesSource('exampleRubrics', value);
  });

  test('two empty sides are not "the same"', async () => {
    const { code, out, err } = await cli(['compare']);

    assert.equal(code, 1, out);
    assert.doesNotMatch(out, /The same/);
    assert.match(err, /no entries under countriesAndGrades and gradeScales and exampleRubrics\./);
  });

  test('the source is only read', async () => {
    const targets = targetsFrom(env);
    const copy = openSession('copy', targets, null);
    const compare = openSession('compare', targets, null);
    try {
      assert.equal(typeof copy.session.source, 'function');
      for (const side of [compare.session.source, compare.session.target]) {
        assert.deepEqual(Object.values(side).map((read) => typeof read), ['function', 'function']);
      }
    } finally {
      await copy.close();
      await compare.close();
    }

    const client = connect(targets.source, null, { as: { uid: 'catalogue-reader' } });
    const admin = connect(targets.source, null);
    try {
      await assert.rejects(client.db.ref('gradeScales/x').set(1), /permission/i);
      assert.equal(await peek(SOURCE), null);
      await admin.db.ref('gradeScales/x').set(1);
      assert.equal(await peek(SOURCE, '/gradeScales/x'), 1);
    } finally {
      await client.close();
      await admin.close();
    }
  });

  test('the source is opened as a reader, with a key and with a login', () => {
    const source = { url: 'https://demo-old.firebaseio.com' };
    const target = { url: 'https://demo-new-test.europe-west1.firebasedatabase.app' };
    const READER = { uid: 'catalogue-reader' };
    for (const credential of [credentialIn(fileOf(KEY)).credential, credentialIn(fileOf(LOGIN)).credential]) {
      for (const [command, expected] of [
        ['copy', [[source.url, READER], [target.url, undefined]]],
        ['compare', [[source.url, READER], [source.url, null], [target.url, READER], [target.url, null]]],
      ]) {
        const opened = [];
        const connect = (side, sideKey, options) => {
          opened.push({ url: side.url, sideKey, ...options });
          return { db: {}, close: () => {} };
        };

        openSession(command, { source, target }, credential, connect);

        assert.deepEqual(opened.map(({ url, as }) => [url, as]), expected, command);
        assert.ok(opened.every((connection) => connection.credential === credential && connection.sideKey === null));
      }
    }
  });

  test('a refused source is not opened a second time and nothing is written', async (t) => {
    await fill(SOURCE, catalogue());
    await otherRules(t, SOURCE, everyNode(false));
    const opened = [];
    const connectAndNote = (side, ...rest) => (opened.push(side.name), connect(side, ...rest));

    for (const command of ['copy', 'compare']) {
      opened.length = 0;
      const { session, close } = openSession(command, targetsFrom(env), null, connectAndNote);
      const before = [...opened];
      try {
        await assert.rejects(commands[command]({ ...session, say: () => {}, confirm: () => assert.fail('asked') }), /the source refused a signed-in read/);
      } finally {
        await close();
      }
      assert.deepEqual(opened, before, command);
      assert.equal(await peek(TARGET), null);
    }
  });

  test('copy reads the source as a client, so its rules apply', async (t) => {
    await fill(SOURCE, catalogue());
    await otherRules(t, SOURCE, everyNode(false));

    await assert.rejects(run('copy', [TARGET]), /the source refused a signed-in read/);
    assert.equal(await peek(TARGET), null);
  });

  test('differences: array order counts, key order does not, and a missing node names its entries', () => {
    const { countriesAndGrades, gradeScales, exampleRubrics } = catalogue();
    const turned = (object) => Object.fromEntries(Object.entries(object).reverse());
    const reordered = {
      gradeScales: turned({ ...gradeScales, Germany_IHK: turned(gradeScales.Germany_IHK) }),
      countriesAndGrades,
      exampleRubrics: { v1: turned({ ...exampleRubrics.v1, de: turned(exampleRubrics.v1.de) }) },
    };

    assert.deepEqual(differences(catalogue(), reordered), []);
    // With one entry changed, the node is compared entry by entry.
    const oneChanged = { ...reordered, gradeScales: { ...reordered.gradeScales, Mexico_SEP: scale('SEP', 1.0) } };
    assert.deepEqual(differences(catalogue(), oneChanged), [{ path: 'gradeScales/Mexico_SEP', kind: 'different' }]);
    assert.deepEqual(differences(catalogue(), { countriesAndGrades, exampleRubrics }).map(({ kind }) => kind), ['missing', 'missing', 'missing', 'missing']);
    assert.deepEqual(differences({ gradeScales, exampleRubrics }, catalogue()).map(({ path }) => path), ['countriesAndGrades/Germany', 'countriesAndGrades/Mexico']);
    assert.deepEqual(differences({ gradeScales: 'text' }, {}), [{ path: 'gradeScales', kind: 'different' }]);
  });

  test('differences name each example', () => {
    const lines = (from, to) => differences(from, to).map(({ kind, path }) => `${kind} ${path}`);
    const all = ['de/essay', 'de/talk', 'en/essay'].map((entry) => `exampleRubrics/v1/${entry}`);
    for (const [expected, change] of [
      [['different exampleRubrics/v1/de/talk'], ({ v1 }) => (v1.de.talk.criteria[0].points = 5)],
      [['missing exampleRubrics/v1/de/talk'], ({ v1 }) => delete v1.de.talk],
      [['extra exampleRubrics/v1/en/talk'], ({ v1 }) => (v1.en.talk = example('Talk'))],
      [['extra exampleRubrics/v1/es/essay'], ({ v1 }) => (v1.es = { essay: example('Ensayo') })],
      [['missing exampleRubrics/v1/en/essay', 'extra exampleRubrics/v1/en'], ({ v1 }) => (v1.en = 'text')],
      [[...all.map((path) => `missing ${path}`), 'extra exampleRubrics/v1'], (node) => (node.v1 = 'text')],
    ]) {
      assert.deepEqual(lines(catalogue(), changed(({ exampleRubrics }) => change(exampleRubrics))), expected);
    }

    const { exampleRubrics, ...without } = catalogue();
    assert.deepEqual(lines(catalogue(), without), all.map((path) => `missing ${path}`));
    assert.deepEqual(lines(without, catalogue()), all.map((path) => `extra ${path}`));
    assert.deepEqual(lines({ ...without, exampleRubrics: { v1: 'text' } }, catalogue()), ['missing exampleRubrics/v1', ...all.map((path) => `extra ${path}`)]);
    assert.deepEqual(lines({ exampleRubrics }, { exampleRubrics: 'text' }), ['different exampleRubrics']);
  });

  test('the committed examples count one by one', async () => {
    const v1 = JSON.parse(readFileSync(new URL('../../catalogue/exampleRubrics.v1.json', import.meta.url), 'utf8'));
    await fill(SOURCE, { ...catalogue(), exampleRubrics: { v1 } });
    await fill(TARGET, catalogue());

    const { said } = await run('compare');

    assert.match(said, /^Entries in the source: countriesAndGrades 2, gradeScales 4, exampleRubrics 15$/m);
    assert.match(said, /^Entries in the target: countriesAndGrades 2, gradeScales 4, exampleRubrics 3$/m);
  });

  test('compare finds each kind of difference', async () => {
    await fill(SOURCE, catalogue());
    for (const [expected, change] of [
      ['different  "countriesAndGrades/Germany"', ({ countriesAndGrades }) => countriesAndGrades.Germany.reverse()],
      ['different  "gradeScales/Germany_IHK"', ({ gradeScales }) => (gradeScales.Germany_IHK.grades[1].percentage = 0.9)],
      ['missing  "gradeScales/Mexico_SEP"', ({ gradeScales }) => delete gradeScales.Mexico_SEP],
      ['extra  "countriesAndGrades/USA"', ({ countriesAndGrades }) => (countriesAndGrades.USA = ['GPA'])],
      ['different  "exampleRubrics/v1/de/essay"', ({ exampleRubrics }) => (exampleRubrics.v1.de.essay.title = 'Bericht')],
    ]) {
      await seed(TARGET, '/', null);
      await fill(TARGET, changed(change));

      const { same, said } = await run('compare');

      assert.equal(same, false, expected);
      assert.deepEqual(said.split('\n').filter((line) => line.startsWith('  ')), [`  ${expected}`]);
    }
  });

  test('compare exits with 1 on a difference and with 0 on the same content', async () => {
    await fill(SOURCE, catalogue());
    const different = await cli(['compare']);
    assert.equal(different.code, 1, different.err);

    // Written entry by entry in another order.
    for (const [node, entries] of Object.entries(catalogue())) {
      for (const [name, value] of Object.entries(entries).reverse()) await seed(TARGET, `/${node}/${name}`, value);
    }
    const same = await cli(['compare']);
    assert.equal(same.code, 0, same.err);
    assert.match(same.out, /The same\./);
  });

  test('compare reads as a client, so a target without the rules is not "the same"', async (t) => {
    await fill(SOURCE, catalogue());
    await fill(TARGET, catalogue());
    await otherRules(t, TARGET, everyNode(undefined));

    await assert.rejects(run('compare'), /Permission denied: the target refused a signed-in read/);

    // A read still open when the connection closes would hold the program until the time limit.
    const { code, err } = await cli(['compare']);
    assert.equal(code, 1, err);
    assert.match(err, /^Permission denied: the target refused a signed-in read of countriesAndGrades\n$/);
  });

  test('compare says who may read signed out', async (t) => {
    await fill(SOURCE, catalogue());
    await fill(TARGET, catalogue());
    await otherRules(t, SOURCE, PRODUCTION_READS);

    const { same, said } = await run('compare');

    assert.equal(same, true);
    assert.match(said, /Signed-out read of the source: countriesAndGrades allowed, gradeScales allowed, exampleRubrics refused$/m);
    assert.match(said, /Signed-out read of the target: countriesAndGrades refused, gradeScales refused, exampleRubrics refused$/m);
  });

  test('only a permission refusal counts as refused', async () => {
    const read = async () => catalogue().gradeScales;
    const broken = async () => {
      throw new Error('Network unreachable');
    };
    const side = { client: read, signedOut: broken };

    await assert.rejects(commands.compare({ source: side, target: side, say: () => {} }), /Network unreachable/);
  });

  test('targets are checked', () => {
    const old = 'https://demo-old.firebaseio.com';
    const eu = 'https://demo-new.europe-west1.firebasedatabase.app';
    const targets = (source, target, environment = 'production') =>
      targetsFrom({ CATALOGUE_SOURCE_URL: source, CATALOGUE_TARGET_URL: target, GOOGLE_APPLICATION_CREDENTIALS: key }, environment);
    const development = 'https://demo-new-test.europe-west1.firebasedatabase.app';

    assert.equal(targets(old, eu).source.name, 'demo-old');
    assert.equal(targets(old, eu).target.name, 'demo-new');
    assert.equal(targets(old, development, 'development').source.name, 'demo-old');
    assert.throws(() => targets(old, eu, 'development'), /CATALOGUE_TARGET_URL names a production database/);
    assert.throws(() => targets(old, development), /CATALOGUE_TARGET_URL names a development database/);
    assert.throws(() => targets(old, development, null), /A real database needs "--env/);
    assert.throws(() => targets(eu, old), /swapped/);
    assert.throws(() => targets(eu, eu), /same database/);
    assert.throws(() => targets(eu, `${eu}/`), /same database/);
    assert.throws(() => targets(old, 'https://demo-new.asia-southeast1.firebasedatabase.app'), /europe-west1/);
    assert.throws(() => targets(old, 'https://demo-new.firebaseio.com'), /europe-west1/);
    assert.throws(() => targets(undefined, eu), /CATALOGUE_SOURCE_URL/);
    assert.throws(() => targets(old, undefined), /CATALOGUE_TARGET_URL/);
    assert.throws(() => targets(`${old}/gradeScales`, eu), /CATALOGUE_SOURCE_URL.*without a path/);
    assert.throws(() => targets(old, `${eu}/gradeScales`), /CATALOGUE_TARGET_URL.*without a path/);
  });

  test('copy refuses a development source for production, compare does not', async () => {
    const real = {
      CATALOGUE_SOURCE_URL: 'https://demo-old-test.europe-west1.firebasedatabase.app',
      CATALOGUE_TARGET_URL: 'https://demo-new.europe-west1.firebasedatabase.app',
      GOOGLE_APPLICATION_CREDENTIALS: key,
    };

    // No "Source" or "Target" line: it stops before a database is opened.
    const { code, out, err } = await cli(['copy', '--env', 'production'], real);

    assert.equal(code, 1, err);
    assert.equal(out, '');
    assert.match(err, /^CATALOGUE_SOURCE_URL names a development database: it is never copied to production\. Nothing was written\./);
    assert.equal(targetsFrom(real, 'production', 'compare').source.name, 'demo-old-test');
  });

  test('the program names both targets first and refuses anything but its two commands', async () => {
    await fill(SOURCE, catalogue());

    const { out } = await cli(['compare']);
    assert.ok(out.startsWith(`Source: development http://${emulator}/?ns=${SOURCE} (EMULATOR ${emulator})\nTarget: development http://${emulator}/?ns=${TARGET}`), out);
    for (const [args, variables] of [[[], env], [['wipe'], env], [['toString'], env], [['copy', 'extra'], env], [['copy'], {}]]) {
      const { code, err } = await cli(args, variables);
      assert.equal(code, 1, args.join(' '));
      assert.match(err, /Usage: node catalogue\.mjs/);
    }
    const production = await cli(['copy', '--env', 'production']);
    assert.equal(production.code, 1);
    assert.match(production.err, /needs the real database/);
    const ended = await cli(['copy', '--env', 'development']);
    assert.equal(ended.code, 1);
    assert.match(ended.err, /^Nothing was written\./);
    assert.equal(await peek(TARGET), null);
  });
});
