// The owner's command line that switches one database off and on. See README.md.
import { realpathSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { databaseIn, managementClient } from '../stop/management.mjs';
import { targetFrom } from './database.mjs';
import { environmentFrom, shownDatabase } from './environment.mjs';
import { credentialIn } from './restoreCredential.mjs';
import { confirmation, terminal } from './review.mjs';
import { printable } from './show.mjs';
import { Stop } from './stop.mjs';

const USAGE = 'Usage: node switch.mjs status|off|on --env development|production';
const URL_VARIABLE = 'SWITCH_DATABASE_URL';
const PROJECT = /^[a-z][a-z0-9-]*$/;
const CHANGES = {
  off: { from: 'ACTIVE', to: 'DISABLED', call: 'disable', note: 'While it is off, nobody can read or write it, these scripts neither. Its data is kept.' },
  on: { from: 'DISABLED', to: 'ACTIVE', call: 'reenable', note: 'First close the incident or snooze the alert, else the database is stopped again: ../stop/README.md.' },
};

function switchTargetFrom(env, environment) {
  if (env.FIREBASE_DATABASE_EMULATOR_HOST) throw new Stop('FIREBASE_DATABASE_EMULATOR_HOST is set, but the emulator has no switch: unset it.');
  if (!PROJECT.test(env.SWITCH_PROJECT ?? '')) throw new Stop(`SWITCH_PROJECT has to be the id of the project\n${USAGE}`);
  try {
    return { ...targetFrom(env, URL_VARIABLE, environment), project: env.SWITCH_PROJECT };
  } catch (error) {
    throw new Stop(`${error.message}\n${USAGE}`);
  }
}

function clientFor({ credential, isLogin }, project, fetch) {
  const token = async () => (await credential.getAccessToken()).access_token;
  return managementClient({ fetch, token, quotaProject: isLogin ? project : undefined });
}

/** The list can be some seconds old, so it gives the full name only and the state is read on its own. */
async function instanceOf(client, { name, project }) {
  const found = (await client.list(project)).find((instance) => databaseIn(instance.name) === name);
  if (!found) throw new Stop(`${URL_VARIABLE} names no database of the project ${project}.`);
  return client.get(found.name);
}

function requireSwitchable({ type, state }, { from }) {
  if (type !== 'USER_DATABASE') {
    throw new Stop('This is not a user database: the default database serves the released old app, and this script never switches it. Nothing was written.');
  }
  if (state !== from) throw new Stop(`A database in the state ${state} cannot be switched. Nothing was written.`);
}

/** A lost answer leaves open whether the server did it. */
async function change(client, name, call) {
  try {
    return await client[call](name);
  } catch (error) {
    throw new Stop(`Failed: ${printable(error.message)}. It may have happened all the same: look with "status".`);
  }
}

/** Returns whether the database is in the state that was asked for. */
async function switchTo(wanted, { client, instance, target, ask, say }) {
  if (instance.type === 'USER_DATABASE' && instance.state === wanted.to) {
    say(`It is already ${wanted.to}: nothing was written.`);
    return true;
  }
  requireSwitchable(instance, wanted);
  say(wanted.note);
  await confirmation(target.name, ask)();
  const { state } = await change(client, instance.name, wanted.call);
  say(`State now: ${state}`);
  return state === wanted.to;
}

/** `services` are what the tests replace: the network and the sign-in. */
export async function main(args, env, { ask, say }, services = {}) {
  const { environment, rest: [command, ...more] } = environmentFrom(args);
  if (!['status', ...Object.keys(CHANGES)].includes(command) || more.length > 0) throw new Stop(USAGE);
  const target = switchTargetFrom(env, environment);
  const signIn = (services.credentialIn ?? credentialIn)(target.keyPath);
  say(`Target: ${shownDatabase(target.url)} (project ${target.project}; sign-in: ${signIn.whose})`);
  const client = clientFor(signIn, target.project, services.fetch);
  const instance = await instanceOf(client, target);
  say(`Instance: ${instance.name}\nState: ${instance.state}\nType: ${instance.type}`);
  return command === 'status' || switchTo(CHANGES[command], { client, instance, target, ask, say });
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
