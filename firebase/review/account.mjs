// The owner's command line for a request by email: a copy of one account's data, or its deletion. See README.md.
import { realpathSync, writeFileSync } from 'node:fs';
import { dirname, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';
import { getAuth } from 'firebase-admin/auth';
import { copyOf, deleteAccount, findAccount, isEmpty, readAccountData, refuseRestore, summary } from './accountData.mjs';
import { connect, isInRepository, targetFrom } from './database.mjs';
import { environmentFrom, shownDatabase, testAccounts } from './environment.mjs';
import { confirmBoth } from './restore.mjs';
import { keyIn, Stop, terminal } from './review.mjs';
import { printable } from './show.mjs';

const USAGE = `Usage: node account.mjs copy <email|uid> <new file>
       node account.mjs delete <email|uid> --remove-shares|--keep-shares
       Each with --env development|production`;
const EMULATOR = /^(127\.0\.0\.1|localhost|\[::1\]):\d+$/;
/** Accounts, their data and their shares live here; the project's older database holds the catalogue alone. */
const ACCOUNT_HOST = '.europe-west1.firebasedatabase.app';

export function argumentsFrom([command, who, last, ...rest]) {
  if (!who || !last || rest.length > 0) throw new Stop(USAGE);
  if (command === 'copy' && !last.startsWith('--')) return { command, options: { who, file: last } };
  if (command === 'delete' && ['--remove-shares', '--keep-shares'].includes(last)) {
    return { command, options: { who, removeShares: last === '--remove-shares' } };
  }
  throw new Stop(USAGE);
}

/** The copy holds names and grades of pupils, and the repository is public. */
function fileOutsideRepository(file) {
  let path;
  try {
    path = realpathSync(dirname(resolve(file))) + sep + file.split(/[/\\]/).pop();
  } catch {
    throw new Stop('The folder of the new file does not exist.');
  }
  if (isInRepository(path)) throw new Stop('The new file would be inside the repository: choose another place.');
  return path;
}

async function copy({ db, auth, say }, { who, file }) {
  const path = fileOutsideRepository(file);
  const account = await findAccount(auth, who);
  const found = await copyOf(db, account);
  const data = await readAccountData(db, account.uid);
  if (!account.user && isEmpty(data)) throw new Stop('Nothing is stored for this account. No file was written.');
  try {
    writeFileSync(path, `${JSON.stringify(found, null, 2)}\n`, { flag: 'wx', mode: 0o600 });
  } catch (error) {
    throw new Stop(`The file was not written: ${error.code ?? error.name}. It must not exist yet.`);
  }
  say(`Account ${printable(account.uid)}. ${summary(data).join('. ')}.`);
  say(`Written to ${path}. It holds personal data: send it over a secure channel and then delete it.`);
  return true;
}

/** Both environments share their sign-ins, so a development run could delete a real one. */
function requireTestAccount(user, allowed) {
  if (allowed.has(user.uid) || allowed.has(user.email?.toLowerCase())) return;
  throw new Stop('A development run deletes only test accounts, and GRADINGSCALE_TEST_ACCOUNTS does not name this one. Nothing was written.');
}

/** `deletable` holds the only sign-ins the run may delete; without it every one. */
async function remove(session, { who, removeShares }) {
  const { db, auth, say, confirm, deletable } = session;
  const account = await findAccount(auth, who);
  const { uid, user } = account;
  if (user && deletable) requireTestAccount(user, deletable);
  await refuseRestore(db, uid);
  const found = await readAccountData(db, uid);
  // Else a mistyped uid would be marked as deleted, and reported as done.
  if (!user && isEmpty(found)) throw new Stop('Nothing is stored for this account: check the uid. Nothing was written.');
  say(`Account ${printable(uid)}. Sign-in: ${user ? user.providerData.map((provider) => printable(provider.providerId)).join(', ') || 'anonymous' : 'none'}.`);
  for (const line of summary(found)) say(line);
  say(`This deletes the sign-in and the synchronised data for good. Shared items: ${removeShares ? 'REMOVED' : 'kept'}.`);
  await confirm(uid);
  await refuseRestore(db, uid);
  await deleteAccount(session, account, removeShares);
  say(`Done. Left: the note of the deletion, the time of the last publication, a ban if there was one, the retired sharer code, reports about withdrawn shares${removeShares ? '' : ', the shared items with the uid and the reports about them'} and backups.`);
  return true;
}

export const commands = { copy, delete: remove };

/** Both emulators or none: else the data would be real and the sign-in not, or the other way round. */
export function targetsFrom(env, environment) {
  let target;
  try {
    target = targetFrom(env, 'ACCOUNT_DATABASE_URL', environment);
  } catch (error) {
    throw new Stop(`${error.message}\n${USAGE}`);
  }
  const authEmulator = env.FIREBASE_AUTH_EMULATOR_HOST || null;
  if (Boolean(target.emulator) !== Boolean(authEmulator)) {
    throw new Stop('Set both FIREBASE_DATABASE_EMULATOR_HOST and FIREBASE_AUTH_EMULATOR_HOST, or neither.');
  }
  if (authEmulator && !EMULATOR.test(authEmulator)) throw new Stop('The sign-in emulator is not on this computer');
  // The sign-in belongs to the whole project: on another database it would go, and the data would stay.
  if (!target.emulator && !new URL(target.url).hostname.endsWith(ACCOUNT_HOST)) {
    throw new Stop(`ACCOUNT_DATABASE_URL has to end in ${ACCOUNT_HOST}: accounts are stored in no other database.`);
  }
  return target;
}

/** An unexpected message can quote a value, so only its kind is printed. */
const failure = (error) => (error instanceof Stop ? error.message : `Failed: ${error.code ?? error.name}.`);

async function main(args, env) {
  const { environment, rest } = environmentFrom(args);
  const { command, options } = argumentsFrom(rest);
  const target = targetsFrom(env, environment);
  const deletable = command === 'delete' && environment === 'development' ? testAccounts(env) : undefined;
  const key = target.emulator ? null : keyIn(target.keyPath);
  const projectId = key?.project_id ?? env.GCLOUD_PROJECT ?? 'demo-gradingscale';
  const io = terminal();
  io.say(`Target: ${shownDatabase(target.url)} (${target.emulator ? `EMULATOR ${target.emulator}` : `project ${printable(projectId)}`})`);
  const { app, db, close } = connect(target, key, { projectId });
  try {
    const session = { db, auth: getAuth(app), ...io, confirm: confirmBoth(target.name, io.ask), deletable };
    process.exitCode = (await commands[command](session, options)) ? 0 : 1;
  } catch (error) {
    const stopped = command === 'delete' && !(error instanceof Stop) ? ' The deletion may be half done: run the same command again.' : '';
    process.stderr.write(`${failure(error)}${stopped}\n`);
    process.exitCode = 1;
  } finally {
    io.close();
    await close();
  }
}

if (process.argv[1] && realpathSync(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main(process.argv.slice(2), process.env).catch((error) => {
    process.stderr.write(`${failure(error)}\n`);
    process.exitCode = 1;
  });
}
