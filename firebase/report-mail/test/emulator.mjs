// The database emulator alone, which posts its events to a service of ours. Without firebase-tools, whose functions
// emulator would run functions of the Firebase SDK only.
import { readdirSync } from 'node:fs';
import { homedir } from 'node:os';
import { join } from 'node:path';
import { freePort, startProgram } from './support.mjs';

const FOLDER = process.env.FIREBASE_EMULATORS_PATH ?? join(homedir(), '.cache', 'firebase', 'emulators');
const JAR = /^firebase-database-emulator-v.*\.jar$/;
const DOWNLOAD = 'npx --yes firebase-tools@15.11.0 setup:emulators:database';

/** Why it throws: a skipped test would look like working triggers. */
function jar() {
  let names = [];
  try {
    names = readdirSync(FOLDER).filter((name) => JAR.test(name));
  } catch { /* No such folder: nothing was downloaded yet. */ }
  if (names.length === 0) throw new Error(`The database emulator is missing. Run: ${DOWNLOAD}`);
  return join(FOLDER, names.sort((a, b) => a.localeCompare(b, 'en', { numeric: true })).at(-1));
}

/** Free ports, so that it runs beside an emulator which is open already. */
export async function startEmulator(functionsPort) {
  const port = await freePort();
  const host = `127.0.0.1:${port}`;
  const { stop } = await startProgram('java', [
    '-jar', jar(), '--host', '127.0.0.1', '--port', String(port),
    '--functions_emulator_host', '127.0.0.1', '--functions_emulator_port', String(functionsPort),
  ], { url: `http://${host}/.json?ns=demo-start` });
  return { host, stop };
}

/** In the form of the Firebase command line. The emulator takes every instance for one of `us-central1`. */
export async function register(host, namespace, { name, event, path }) {
  const response = await fetch(`http://${host}/.settings/functionTriggers.json`, {
    method: 'POST',
    headers: { authorization: 'Bearer owner' },
    body: JSON.stringify({
      name: `projects/demo-gradingscale/locations/us-central1/triggers/${name}`,
      topic: `projects/demo-gradingscale/topics/${name}`,
      namespacePattern: namespace,
      event,
      path,
    }),
  });
  if (!response.ok) throw new Error(`The trigger ${name} was refused: ${response.status} ${await response.text()}`);
}
