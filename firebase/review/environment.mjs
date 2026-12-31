// Which environment a script works on: development and production are told apart by the name of the database.
import { readFileSync } from 'node:fs';
import { homedir } from 'node:os';
import { join } from 'node:path';
import { Stop } from './stop.mjs';

const ENVIRONMENTS = ['development', 'production'];
/** Why: user data and these rules belong to europe-west1 only; the default database, which the released old app reads, is elsewhere. */
export const EUROPE_HOST = '.europe-west1.firebasedatabase.app';
const FLAG = '"--env development" or "--env production"';
/** The database is the first part of the host, which has no more parts than the two forms Firebase gives out. */
const INSTANCE_HOST = /^([a-z0-9-]+)(?:\.firebaseio\.com|\.[a-z0-9-]+\.firebasedatabase\.app)$/;
const DEVELOPMENT_NAME = /-(?:test|dev)$/;
const THIS_COMPUTER = ['127.0.0.1', 'localhost', '10.0.2.2', '[::1]'];
const TEST_ACCOUNTS = 'GRADINGSCALE_TEST_ACCOUNTS';

/** Takes `--env development|production` out of the arguments. It has no default, so nobody writes to production by forgetting it. */
export function environmentFrom(args) {
  const at = args.indexOf('--env');
  if (at < 0) return { environment: undefined, rest: args };
  const environment = args[at + 1];
  const rest = args.toSpliced(at, 2);
  if (!ENVIRONMENTS.includes(environment) || rest.includes('--env')) throw new Stop(`Give ${FLAG}, once.`);
  return { environment, rest };
}

const isWhole = (url) => url.href === `${url.origin}/`;

/** The name of the database that `address` opens, or null for anything but the plain https address of a Firebase database. */
export function instanceNameOf(address) {
  const url = URL.parse(address);
  if (url?.protocol !== 'https:' || !isWhole(url) || url.port) return null;
  return INSTANCE_HOST.exec(url.hostname)?.[1] ?? null;
}

function isLocal(url) {
  if (url.username || url.password || url.pathname !== '/' || url.hash) return false;
  if (THIS_COMPUTER.includes(url.hostname)) return ['http:', 'https:'].includes(url.protocol);
  return url.protocol === 'https:' && isWhole(url) && url.hostname.endsWith('.invalid');
}

/** Null for neither. The app's build decides by the same rule: `../database-addresses.json` holds the cases of both. */
export function environmentOf(address) {
  const name = instanceNameOf(address);
  if (name !== null) return DEVELOPMENT_NAME.test(name) ? 'development' : 'production';
  const url = URL.parse(address);
  return url && isLocal(url) ? 'development' : null;
}

/** The message names `variable` and never the address. */
export function requireDatabaseOf(environment, url, variable) {
  if (!ENVIRONMENTS.includes(environment)) throw new Stop(`A real database needs ${FLAG}.`);
  const found = environmentOf(url);
  if (found === null) throw new Stop(`${variable} is not the address of a database`);
  if (found !== environment) throw new Stop(`${variable} names a ${found} database, but the run is for ${environment}. Nothing was written.`);
}

/** The start of a "Target" line. */
export const shownDatabase = (url) => `${environmentOf(url) === 'production' ? 'PRODUCTION' : 'development'} ${url}`;

/** As the app's build reads a properties file: the last line of the name counts. */
const lastValueOf = (properties, name) => properties.split(/\r?\n/)
  .map((line) => /^\s*([^\s=:#!]+)\s*[=:](.*)$/.exec(line))
  .filter((line) => line?.[1] === name)
  .at(-1)?.[2] ?? '';

function developmentProperties(env, home) {
  const folder = env.GRADINGSCALE_CONFIG_DIR || join(home, '.config', 'gradingscale2');
  try {
    return readFileSync(join(folder, 'development', 'environment.properties'), 'utf8');
  } catch (error) {
    if (error.code === 'ENOENT') return '';
    throw new Stop(`The file with ${TEST_ACCOUNTS} cannot be read: ${error.code ?? error.name}.`);
  }
}

/** The sign-ins which a development run may delete: emails in lower case, and uids. Without a file there are none. */
export function testAccounts(env, home = homedir()) {
  const entries = lastValueOf(developmentProperties(env, home), TEST_ACCOUNTS).split(',').map((entry) => entry.trim());
  return new Set(entries.filter(Boolean).map((entry) => (entry.includes('@') ? entry.toLowerCase() : entry)));
}
