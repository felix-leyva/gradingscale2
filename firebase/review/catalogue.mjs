// The owner's command line that copies the public catalogue to another instance and compares both. See README.md.
import { realpathSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { isDeepStrictEqual } from 'node:util';
import { answered, connect as connectTo, databaseFrom, readerOf, targetFrom } from './database.mjs';
import { environmentFrom, environmentOf, EUROPE_HOST, shownDatabase } from './environment.mjs';
import { credentialIn } from './restoreCredential.mjs';
import { confirmation, Stop, terminal } from './review.mjs';
import { printable } from './show.mjs';

const USAGE = 'Usage: node catalogue.mjs copy | compare, and --env development|production for the target';
/** A signed-in client as the rules see one: the source is never opened as admin. */
const READER = { uid: 'catalogue-reader' };

/**
 * The level below each node on which an entry lies: /exampleRubrics/v1/<language>/<id>. Why: the owner judges a copy by
 * its entries, and "v1" would say nothing.
 */
const ENTRY_LEVELS = { countriesAndGrades: 1, gradeScales: 1, exampleRubrics: 3 };

/** Why: only these nodes ever move, whatever else either database holds. */
export const NODES = Object.keys(ENTRY_LEVELS);

/**
 * Why: swapped addresses would overwrite the instance that installed versions use. `environment` is about the target:
 * the source is only read, so it may be production in either case. A `copy` into production never takes a development
 * source: nothing done in development may reach production.
 */
export function targetsFrom(env, environment, command) {
  const source = databaseFrom(env, 'CATALOGUE_SOURCE_URL');
  const target = targetFrom(env, 'CATALOGUE_TARGET_URL', environment);
  if (source.url === target.url) throw new Error('CATALOGUE_SOURCE_URL and CATALOGUE_TARGET_URL name the same database');
  if (!target.emulator && !new URL(target.url).hostname.endsWith(EUROPE_HOST)) {
    throw new Error(`CATALOGUE_TARGET_URL has to end in ${EUROPE_HOST}: are the two addresses swapped?`);
  }
  if (command === 'copy' && environment === 'production' && environmentOf(source.url) === 'development') {
    throw new Error('CATALOGUE_SOURCE_URL names a development database: it is never copied to production. Nothing was written.');
  }
  return { source, target };
}

const isTree = (value) => value === null || typeof value === 'object';

/** Pairs of path and value. A value that ends above the level of the entries is one at its own path, so nothing is hidden. */
function entriesOf(path, value, level) {
  if (value === null) return [];
  if (level === 0 || typeof value !== 'object') return [[path, value]];
  return Object.entries(value).flatMap(([key, child]) => entriesOf(`${path}/${key}`, child, level - 1));
}

function entryDifference(path, source, target) {
  if (!target.has(path)) return [{ path, kind: 'missing' }];
  if (!source.has(path)) return [{ path, kind: 'extra' }];
  return isDeepStrictEqual(source.get(path), target.get(path)) ? [] : [{ path, kind: 'different' }];
}

function nodeDifferences(node, source = null, target = null) {
  if (!isTree(source) || !isTree(target)) return isDeepStrictEqual(source, target) ? [] : [{ path: node, kind: 'different' }];
  const [from, to] = [source, target].map((value) => new Map(entriesOf(node, value, ENTRY_LEVELS[node])));
  const paths = new Set([...from.keys(), ...to.keys()]);
  return [...paths].flatMap((path) => entryDifference(path, from, to));
}

/** Why: names what differs per entry, so a person can judge it. [] means the same. */
export const differences = (source, target) => NODES.flatMap((node) => nodeDifferences(node, source[node], target[node]));

const isRefusal = (error) => error.message === 'Permission denied';

async function valueOf(read, node, side) {
  try {
    return await read(node);
  } catch (error) {
    if (!isRefusal(error)) throw error;
    throw new Stop(`Permission denied: the ${side} refused a signed-in read of ${node}`);
  }
}

// One node at a time, here and for signed out: a read still open when a refusal closes the connection never settles,
// and its time limit would hold the run.
async function valuesOf(read, side) {
  const values = {};
  for (const node of NODES) values[node] = await valueOf(read, node, side);
  return values;
}

const isKeyed = (value) => value !== null && typeof value === 'object' && !Array.isArray(value);

/** Only objects keyed by name count, on every level: a text would count its characters, and the app cannot read a list. */
function entryCount(value, level) {
  if (level === 0) return 1;
  if (!isKeyed(value)) return 0;
  return Object.values(value).reduce((sum, child) => sum + entryCount(child, level - 1), 0);
}

const nodeCount = (node, values) => entryCount(values[node], ENTRY_LEVELS[node]);

const counts = (side, values) => `Entries in the ${side}: ${NODES.map((node) => `${node} ${nodeCount(node, values)}`).join(', ')}`;

function report(found, say) {
  if (found.length === 0) return say('The same.');
  say(`${found.length} differences ("missing" and "extra" are about the target):`);
  for (const { path, kind } of found) say(`  ${kind}  ${printable(path)}`);
}

/** Only a refusal by the rules is an answer: after any other error nobody knows who may read. */
async function allowed(read, node) {
  try {
    await read(node);
    return true;
  } catch (error) {
    if (isRefusal(error)) return false;
    throw error;
  }
}

async function signedOutLine(side, read) {
  const answers = [];
  for (const node of NODES) answers.push(`${node} ${(await allowed(read, node)) ? 'allowed' : 'refused'}`);
  return `Signed-out read of the ${side}: ${answers.join(', ')}`;
}

/** Why: such a source would empty or spoil the target, and two empty sides would pass as "the same". */
function requireCatalogue(source) {
  const empty = NODES.filter((node) => nodeCount(node, source) === 0);
  if (empty.length > 0) throw new Stop(`The source has no entries under ${empty.join(' and ')}. Nothing was written.`);
}

/** Replaces the three nodes of the target with those of the source; true when both are the same afterwards. */
export async function copy({ source, target, say, confirm }) {
  const from = await valuesOf(source, 'source');
  requireCatalogue(from);
  const readTarget = readerOf(target);
  const before = await valuesOf(readTarget, 'target');
  say(counts('source', from));
  say(counts('target', before));
  const found = differences(from, before);
  if (found.length === 0) {
    say('Already the same: nothing was written.');
    return true;
  }
  report(found, say);
  await confirm();
  // One update of all nodes, so readers never see a list without its scales.
  await answered(target.ref().update(from));
  const left = differences(from, await valuesOf(readTarget, 'target'));
  report(left, say);
  return left.length === 0;
}

/** Reads both sides as a signed-in client, so it also proves their rules; true when both are the same. */
export async function compare({ source, target, say }) {
  const from = await valuesOf(source.client, 'source');
  requireCatalogue(from);
  const to = await valuesOf(target.client, 'target');
  say(counts('source', from));
  say(counts('target', to));
  say(await signedOutLine('source', source.signedOut));
  say(await signedOutLine('target', target.signedOut));
  const found = differences(from, to);
  report(found, say);
  return found.length === 0;
}

export const commands = { copy, compare };

/**
 * What a command gets: read functions, and for `copy` the admin's handle of the target alone. Whatever `credential` is,
 * the source is opened as READER, and never again in another way when it refuses.
 */
export function openSession(command, { source, target }, credential, connect = connectTo) {
  const connections = [];
  const open = (side, as) => {
    const connection = connect(side, null, { as, credential });
    connections.push(connection);
    return connection.db;
  };
  const readers = (side) => ({ client: readerOf(open(side, READER)), signedOut: readerOf(open(side, null)) });
  const session = command === 'copy'
    ? { source: readerOf(open(source, READER)), target: open(target) }
    : { source: readers(source), target: readers(target) };
  return { session, close: () => Promise.all(connections.map((connection) => connection.close())) };
}

function targetsOrUsage(env, environment, command) {
  try {
    return targetsFrom(env, environment, command);
  } catch (error) {
    throw new Stop(`${error.message}\n${USAGE}`);
  }
}

async function main(args, env) {
  const { environment, rest: [command, ...rest] } = environmentFrom(args);
  if (!Object.hasOwn(commands, command ?? '') || rest.length > 0) throw new Stop(USAGE);
  const targets = targetsOrUsage(env, environment, command);
  const { source, target } = targets;
  // One key or login: both instances are in the same project.
  const signIn = target.emulator ? null : credentialIn(target.keyPath);
  const where = signIn?.whose ?? `EMULATOR ${target.emulator}`;
  const io = terminal();
  io.say(`Source: ${shownDatabase(source.url)} (${where})`);
  io.say(`Target: ${shownDatabase(target.url)} (${where})`);
  const { session, close } = openSession(command, targets, signIn?.credential);
  try {
    const same = await commands[command]({ ...session, say: io.say, confirm: confirmation(target.name, io.ask) });
    process.exitCode = same ? 0 : 1;
  } finally {
    io.close();
    await close();
  }
}

if (process.argv[1] && realpathSync(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main(process.argv.slice(2), process.env).catch((error) => {
    process.stderr.write(`${error instanceof Stop ? error.message : printable(error.message)}\n`);
    process.exitCode = 1;
  });
}
