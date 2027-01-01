// The owner's command line for shares and people that need a look. See README.md.
import { readFileSync, realpathSync } from 'node:fs';
import { createInterface } from 'node:readline';
import { fileURLToPath } from 'node:url';
import { getAuth } from 'firebase-admin/auth';
import {
  approve, connect, createdAtOf, heldIds, namesSomeone, read, readQueue, release, reportsSince, requireSameEmulators, takeDown, targetFrom,
} from './database.mjs';
import { reportedEarlier } from './earlierWalk.mjs';
import { environmentFrom, shownDatabase } from './environment.mjs';
import { find, isSearchable } from './find.mjs';
import { noteRemoval } from './notice.mjs';
import { readPeople } from './people.mjs';
import { banCode, noteRemovedReports, offerBans, reportedPerson } from './peopleWalk.mjs';
import { choose, decide, dismissShown, isYes } from './prompts.mjs';
import { date, described, earlierShare, MAX_REPORTS, printable, reportsText, SHARE_ID, shownId, summary } from './show.mjs';
import { Stop } from './stop.mjs';

const USAGE = 'Usage: node review.mjs list | review | reports | takedown <shareId> | ban <code> | find <text>, and --env development|production';

export { Stop };

/** `ask` resolves to the typed line, or null at the end of the input. */
export function confirmation(name, ask) {
  let confirmed = false;
  return async () => {
    if (confirmed) return;
    if ((await ask(`This run is about to write. Type ${name} to go on> `)) !== name) throw new Stop('Nothing was written.');
    confirmed = true;
  };
}

async function list({ db, say }) {
  const queue = await readQueue(db);
  const reportsOf = new Map(queue.reported.map(({ id, reports }) => [id, reports.length]));
  const groups = { pending: queue.pending, unlisted: queue.unlisted, reported: [...reportsOf.keys()], held: queue.held };
  const ids = new Set(Object.values(groups).flat());
  const people = await readPeople(db);
  if (ids.size === 0 && people.length === 0 && queue.earlier.length === 0) say('Nothing to look at.');
  for (const id of ids) {
    const kinds = Object.keys(groups).filter((kind) => groups[kind].includes(id));
    const item = await read(db, `items/${id}`);
    const about = item ? `${printable(item.type)} ${printable(item.meta?.country)} ${printable(item.meta?.name)} ${date(item.createdAt)}` : 'no item';
    say(`${kinds.join('+')}  ${shownId(id)}  ${about}  reports: ${reportsOf.get(id) ?? 0}`);
  }
  for (const { code, reports: aboutThem } of people) say(`person-reported  ${shownId(code)}  reports: ${aboutThem.length}`);
  for (const { id, reports: left, gone } of queue.earlier) say(`reported-earlier  ${shownId(id)}  ${earlierShare(gone)}  reports: ${left.length}`);
}

async function releaseHeld({ db, say, confirm }) {
  const held = await heldIds(db);
  if (held.length === 0) return;
  say(`Still held by an interrupted run, releasing: ${held.map(shownId).join(' ')}`);
  await confirm();
  for (const id of held) await release(db, id);
}

async function reject(session, id, item) {
  await noteRemovedReports(session, id, item?.meta?.by);
  await noteRemoval(session, item?.meta?.by, [{ id, item }]);
  if (await isYes(session.ask, `Take down ${summary(id, item)}?`)) await decide(session, takeDown, id, createdAtOf(item));
}

async function review(session) {
  await releaseHeld(session);
  const { pending, unlisted } = await readQueue(session.db);
  for (const id of [...pending, ...unlisted]) {
    const item = await read(session.db, `items/${id}`);
    const { text, readable } = described(id, item);
    session.say(text);
    // A hand-made request can leave a pending entry at a listed item: that one can only be taken down.
    const approvable = readable && pending.includes(id) && item.listed === false;
    const menu = `${approvable ? '[a]pprove ' : ''}[r]eject [s]kip [q]uit`;
    const answer = await choose(session.ask, `${summary(id, item)}\n${menu}> `, [...(approvable ? ['a'] : []), 'r', 's', 'q']);
    if (answer === 'q') return;
    if (answer === 'a') await decide(session, approve, id, createdAtOf(item));
    if (answer === 'r') await reject(session, id, item);
  }
  session.say('End of the queue.');
}

/** As `reject`, with the bans offered first: a takedown removes owners/{id}, which names whom to ban. */
async function rejectReported(session, id, item) {
  await noteRemovedReports(session, id, item?.meta?.by);
  await noteRemoval(session, item?.meta?.by, [{ id, item }]);
  if (!(await isYes(session.ask, `Take down ${summary(id, item)}?`))) return;
  await offerBans(session, item?.meta?.by, [{ id, item }]);
  await decide(session, takeDown, id, createdAtOf(item));
}

async function reportedItem(session, { id, reports: queued }) {
  const item = await read(session.db, `items/${id}`);
  // The walk waits for a person, so the item may have been replaced since the queue was read.
  const current = reportsSince(queued, createdAtOf(item));
  if (current.length === 0) return 's';
  session.say(`${described(id, item).text}\n${reportsText(current)}`);
  const answer = await choose(session.ask, `${summary(id, item)}\n[t]ake down [d]ismiss [s]kip [q]uit> `, ['t', 'd', 's', 'q']);
  if (answer === 't') await rejectReported(session, id, item);
  if (answer === 'd') await dismissShown(session, 'reports', current.slice(0, MAX_REPORTS));
  return answer;
}

/**
 * Reports about items and about people in one walk: the app promises that those which name a person come first. The
 * reports about earlier shares follow after all of these, again those which name a person first.
 */
async function reports(session) {
  await releaseHeld(session);
  const { reported, earlier } = await readQueue(session.db);
  const people = await readPeople(session.db);
  const walked = new Set();
  const walkPerson = async (code) => {
    if (walked.has(code)) return 's';
    walked.add(code);
    return reportedPerson(session, code);
  };
  // A takedown of a share removes the reports about its sharer sent from it, so the person is walked before the share.
  const walkItem = async (entry) => {
    const code = await read(session.db, `items/${entry.id}/meta/by`);
    if (people.some((person) => person.code === code) && (await walkPerson(code)) === 'q') return 'q';
    return reportedItem(session, entry);
  };
  const steps = [
    ...reported.map((entry) => ({ entry, step: () => walkItem(entry) })),
    ...people.map((entry) => ({ entry, step: () => walkPerson(entry.code) })),
  ].sort((a, b) => Number(namesSomeone(b.entry)) - Number(namesSomeone(a.entry)));
  const earlierSteps = earlier.map(({ id }) => ({ step: () => reportedEarlier(session, id) }));
  for (const { step } of [...steps, ...earlierSteps]) {
    if ((await step()) === 'q') return;
  }
  session.say('End of the reports.');
}

/** Also for an id whose item is gone: shows and removes whatever is left under it. */
async function takedown(session, id) {
  await releaseHeld(session);
  const item = await read(session.db, `items/${id}`);
  const places = ['index/gradeScales', 'index/rubrics', 'pending', 'owners', 'reports', 'personReports'];
  const left = [];
  for (const place of places) {
    if ((await read(session.db, `${place}/${id}`)) !== null) left.push(place);
  }
  if (!item && left.length === 0) return session.say('Nothing is stored under this id.');
  // Both go with the takedown, and a ban needs one of them: `ban` has to run before it.
  const code = item?.meta?.by === undefined ? 'none' : shownId(item.meta.by);
  const owner = await read(session.db, `owners/${id}`);
  const aboutPeople = Object.values((await read(session.db, `personReports/${id}`)) ?? {});
  const named = [...new Set(aboutPeople.map((report) => String(report?.by)))].sort().map(shownId);
  const reportedCodes = named.length > 0 ? `\nreports about people name: ${named.join(' ')}` : '';
  const others = item?.meta?.by === undefined ? '' : `\n"ban ${code}" lists the code's other shares.`;
  const about = `sharer code: ${code}\nowner: ${owner === null ? 'none' : printable(owner)}${reportedCodes}${others}`;
  session.say(`${described(id, item).text}\n${about}\nalso under: ${left.join(', ') || 'nothing'}`);
  await reject(session, id, item);
}

export const commands = { list, review, reports, takedown, ban: banCode, find };

export function terminal() {
  let lines = null;
  let closed = false;
  const ask = (prompt) => new Promise((resolve) => {
    lines ??= createInterface({ input: process.stdin, output: process.stdout }).once('close', () => { closed = true; });
    if (closed) return resolve(null);
    const ended = () => resolve(null);
    lines.once('close', ended);
    // A line typed before the question is dropped, so no answer applies to an item that was not shown yet.
    lines.question(prompt, (answer) => {
      lines.off('close', ended);
      resolve(answer);
    });
  });
  const say = (text) => process.stdout.write(`${text}\n`);
  return { ask, say, inputEnded: () => closed, close: () => lines?.close() };
}

export function jsonOfCredentials(path) {
  try {
    return JSON.parse(readFileSync(path, 'utf8'));
  } catch {
    // The parser's message would quote the file, and with it the secret.
    throw new Stop('The file that GOOGLE_APPLICATION_CREDENTIALS names cannot be read as JSON');
  }
}

export function keyIn(path) {
  const key = jsonOfCredentials(path);
  // Without a key object the SDK would look for other credentials on this computer.
  if (typeof key?.project_id !== 'string') throw new Stop('The key file is not a service-account key: it has no project_id');
  return key;
}

function targetOrUsage(env, environment) {
  try {
    return targetFrom(env, 'REVIEW_DATABASE_URL', environment);
  } catch (error) {
    throw new Stop(`${error.message}\n${USAGE}`);
  }
}

/** A share id and a sharer code have the same form. */
function takes(command, argument) {
  if (command === 'takedown' || command === 'ban') return SHARE_ID.test(argument ?? '');
  return command === 'find' ? isSearchable(argument ?? '') : argument === undefined;
}

async function main(args, env) {
  const { environment, rest: [command, argument, ...rest] } = environmentFrom(args);
  if (!Object.hasOwn(commands, command ?? '') || rest.length > 0 || !takes(command, argument)) throw new Stop(USAGE);
  const target = targetOrUsage(env, environment);
  requireSameEmulators(env, target);
  const key = target.emulator ? null : keyIn(target.keyPath);
  const io = terminal();
  const projectId = key?.project_id ?? env.GCLOUD_PROJECT ?? 'demo-gradingscale';
  io.say(`Target: ${shownDatabase(target.url)} (${target.emulator ? `EMULATOR ${target.emulator}` : `project ${printable(projectId)}`})`);
  const { app, db, close } = connect(target, key, { projectId });
  try {
    await commands[command]({ db, auth: getAuth(app), ...io, confirm: confirmation(target.name, io.ask) }, argument);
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
