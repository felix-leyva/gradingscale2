// The owner's command line for shares that need a look. See README.md.
import { readFileSync, realpathSync } from 'node:fs';
import { createInterface } from 'node:readline';
import { fileURLToPath } from 'node:url';
import { approve, connect, createdAtOf, heldIds, read, readQueue, release, reportsSince, takeDown, targetFrom } from './database.mjs';
import { date, itemText, printable, reportsText, SHARE_ID, shownId, summary } from './show.mjs';

const USAGE = 'Usage: node review.mjs list | review | reports | takedown <shareId>';

/** A reason to end the run which is the script's own text, so it is printed as it is. */
export class Stop extends Error {}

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
  if (ids.size === 0) say('Nothing to look at.');
  for (const id of ids) {
    const kinds = Object.keys(groups).filter((kind) => groups[kind].includes(id));
    const item = await read(db, `items/${id}`);
    const about = item ? `${printable(item.type)} ${printable(item.meta?.country)} ${printable(item.meta?.name)} ${date(item.createdAt)}` : 'no item';
    say(`${kinds.join('+')}  ${shownId(id)}  ${about}  reports: ${reportsOf.get(id) ?? 0}`);
  }
}

async function releaseHeld({ db, say, confirm }) {
  const held = await heldIds(db);
  if (held.length === 0) return;
  say(`Still held by an interrupted run, releasing: ${held.map(shownId).join(' ')}`);
  await confirm();
  for (const id of held) await release(db, id);
}

/** Text that cannot be built must not end the walk: the item can still be rejected, but not approved. */
function described(id, item) {
  try {
    return { text: itemText(id, item), readable: Boolean(item) };
  } catch (error) {
    return { text: `Cannot show ${shownId(id)}: ${printable(error.message)}`, readable: false };
  }
}

async function choose(ask, prompt, choices) {
  let answer;
  do answer = await ask(prompt);
  while (answer !== null && !choices.includes(answer));
  return answer ?? 'q';
}

async function decide({ db, say, confirm }, action, id, createdAt) {
  await confirm();
  try {
    const result = await action(db, id, createdAt);
    say(result === 'done' ? 'Done.' : 'Changed meanwhile: nothing was written. Run again to see it.');
  } catch (error) {
    say(`Failed: ${printable(error.message)}. "list" shows what is there now.`);
  }
}

async function reject(session, id, item) {
  if ((await session.ask(`Take down ${summary(id, item)}? [y/N]> `)) === 'y') await decide(session, takeDown, id, createdAtOf(item));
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

async function reports(session) {
  await releaseHeld(session);
  const { reported } = await readQueue(session.db);
  for (const { id, reports: queued } of reported) {
    const item = await read(session.db, `items/${id}`);
    // The walk waits for a person, so the item may have been replaced since the queue was read.
    const current = reportsSince(queued, createdAtOf(item));
    if (current.length === 0) continue;
    session.say(`${described(id, item).text}\n${reportsText(current)}`);
    const answer = await choose(session.ask, `${summary(id, item)}\n[t]ake down [s]kip [q]uit> `, ['t', 's', 'q']);
    if (answer === 'q') return;
    if (answer === 't') await reject(session, id, item);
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
  session.say(`${described(id, item).text}\nalso under: ${left.join(', ') || 'nothing'}`);
  await reject(session, id, item);
}

export const commands = { list, review, reports, takedown };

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
  return { ask, say: (text) => process.stdout.write(`${text}\n`), close: () => lines?.close() };
}

export function keyIn(path) {
  let key;
  try {
    key = JSON.parse(readFileSync(path, 'utf8'));
  } catch {
    // The parser's message would quote the key.
    throw new Stop('The key file cannot be read as JSON');
  }
  // Without a key object the SDK would look for other credentials on this computer.
  if (typeof key?.project_id !== 'string') throw new Stop('The key file is not a service-account key: it has no project_id');
  return key;
}

function targetOrUsage(env) {
  try {
    return targetFrom(env);
  } catch (error) {
    throw new Stop(`${error.message}\n${USAGE}`);
  }
}

async function main([command, id, ...rest], env) {
  const takesId = command === 'takedown';
  if (!Object.hasOwn(commands, command ?? '') || rest.length > 0 || (takesId ? !SHARE_ID.test(id ?? '') : id !== undefined)) {
    throw new Stop(USAGE);
  }
  const target = targetOrUsage(env);
  const key = target.emulator ? null : keyIn(target.keyPath);
  const io = terminal();
  io.say(`Target: ${target.url} (${target.emulator ? `EMULATOR ${target.emulator}` : `project ${printable(key.project_id)}`})`);
  const { db, close } = connect(target, key);
  try {
    await commands[command]({ db, ...io, confirm: confirmation(target.name, io.ask) }, id);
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
