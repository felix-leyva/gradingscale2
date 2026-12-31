// The owner's command line that publishes ../database.rules.json to one database. See README.md.
import { spawnSync } from 'node:child_process';
import { copyFileSync, mkdtempSync, realpathSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { environmentFrom, EUROPE_HOST, instanceNameOf, requireDatabaseOf, shownDatabase } from './environment.mjs';
import { confirmation, terminal } from './review.mjs';
import { printable } from './show.mjs';
import { Stop } from './stop.mjs';

const USAGE = 'Usage: node deployRules.mjs --env development|production [--check]';
const URL_VARIABLE = 'RULES_DATABASE_URL';
const RULES = 'database.rules.json';
const DEFAULT_SUFFIX = '-default-rtdb';
const WHY_NOT_DEFAULT = 'the default database serves the released old app, which reads without signing in; it has rules of its own. Nothing was deployed.';
const PROJECT = /^[a-z][a-z0-9-]*$/;
const FIREBASE = ['--yes', 'firebase-tools@15.11.0', 'deploy', '--only', 'database', '--project'];

/** Why the name as well as the host: the Firebase command line gets only the name, so a wrong host would hide the default database. */
function requireRulesTarget(url, name, project) {
  if (!new URL(url).hostname.endsWith(EUROPE_HOST)) throw new Stop(`${URL_VARIABLE} has to end in ${EUROPE_HOST}: ${WHY_NOT_DEFAULT}`);
  if (name === project || name.endsWith(DEFAULT_SUFFIX)) throw new Stop(`${URL_VARIABLE} names the default database: ${WHY_NOT_DEFAULT}`);
}

/** No key: the Firebase command line signs in itself. */
export function rulesTargetFrom(env, environment) {
  if (env.FIREBASE_DATABASE_EMULATOR_HOST) throw new Stop('FIREBASE_DATABASE_EMULATOR_HOST is set, but a deploy goes to a real database: unset it.');
  if (env.FIREBASE_REALTIME_URL) throw new Stop('FIREBASE_REALTIME_URL is set, and the Firebase command line would deploy there instead: unset it.');
  const url = env[URL_VARIABLE]?.trim() ?? '';
  const name = instanceNameOf(url);
  if (name === null) throw new Stop(`${URL_VARIABLE} has to be the https address of a Firebase database, without a path\n${USAGE}`);
  requireDatabaseOf(environment, url, URL_VARIABLE);
  if (!PROJECT.test(env.RULES_PROJECT ?? '')) throw new Stop(`RULES_PROJECT has to be the id of the project\n${USAGE}`);
  requireRulesTarget(url, name, env.RULES_PROJECT);
  return { environment, url: new URL(url).origin, name, project: env.RULES_PROJECT };
}

/** Returns the exit code. */
const runInFolder = (command, args, folder) => spawnSync(command, args, { cwd: folder, stdio: 'inherit' }).status ?? 1;

/**
 * Why a folder of its own: the committed `firebase.json` names no database, so that a plain deploy publishes nothing.
 * Returns whether the rules were published, or would be with `check`.
 */
export function deployRules({ name, project }, say, { check = false, run = runInFolder } = {}) {
  const config = { database: [{ instance: name, rules: RULES }] };
  const args = [...FIREBASE, project];
  say(`firebase.json: ${JSON.stringify(config)}`);
  say(`npx ${args.join(' ')}`);
  if (check) {
    say('Only checked: nothing was deployed.');
    return true;
  }
  const folder = mkdtempSync(join(tmpdir(), 'deploy-rules-'));
  try {
    writeFileSync(join(folder, 'firebase.json'), JSON.stringify(config));
    copyFileSync(new URL(`../${RULES}`, import.meta.url), join(folder, RULES));
    const deployed = run('npx', args, folder) === 0;
    if (!deployed) say('The deploy failed: look in the console which rules the database has now.');
    return deployed;
  } finally {
    rmSync(folder, { recursive: true, force: true });
  }
}

export async function main(args, env, { ask, say }, run) {
  const { environment, rest } = environmentFrom(args);
  const check = rest[0] === '--check';
  if (rest.length > (check ? 1 : 0)) throw new Stop(USAGE);
  const target = rulesTargetFrom(env, environment);
  say(`Target: ${shownDatabase(target.url)} (project ${printable(target.project)})`);
  if (!check && environment === 'production') await confirmation(target.name, ask)();
  return deployRules(target, say, { check, run });
}

if (process.argv[1] && realpathSync(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const io = terminal();
  try {
    process.exitCode = (await main(process.argv.slice(2), process.env, io)) ? 0 : 1;
  } catch (error) {
    process.stderr.write(`${error instanceof Stop ? error.message : printable(error.message)}\n`);
    process.exitCode = 1;
  } finally {
    io.close();
  }
}
