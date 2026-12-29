// What the owner is shown and asked about one sharer code, and the questions of a ban.
import { createdAtOf, read, takeDown } from './database.mjs';
import { ban, readPeople, sharesOf, suspects } from './people.mjs';
import { choose, decide, dismissShown, isYes } from './prompts.mjs';
import { date, described, MAX_REPORTS, personReportsText, printable, shownId, summary } from './show.mjs';

/** One question for each uid, with the places which name it: an owner may name another teacher's uid. */
export async function offerBans({ db, ask, say, confirm }, code, ids) {
  const { uids, notes } = await suspects(db, code, ids);
  for (const note of notes) say(note);
  if (uids.size === 0) return say('Nobody to ban.');
  for (const [uid, places] of uids) {
    if (!(await isYes(ask, `Ban ${printable(uid)}, named by ${places.join(' and ')}?`))) continue;
    await confirm();
    await ban(db, uid);
    say(`Banned: ${printable(uid)}`);
  }
}

/** The shares named in `full` are printed with their content, the others in one line. */
async function showShares({ db, say }, ids, full = new Set()) {
  const shares = [];
  for (const id of ids) {
    const item = await read(db, `items/${id}`);
    const owner = await read(db, `owners/${id}`);
    const line = `--- ${printable(item?.type)} ${date(item?.createdAt)} ${summary(id, item)}`;
    say(`${full.has(id) ? described(id, item).text : line}\nowner: ${owner === null ? 'none' : printable(owner)}`);
    shares.push({ id, item });
  }
  return shares;
}

async function takeAllDown(session, code, shares) {
  if (!(await isYes(session.ask, `Take down all ${shares.length} shares of ${shownId(code)}?`))) return;
  // A takedown removes owners/{id}, so the bans are offered while the owners are there.
  await offerBans(session, code, shares.map(({ id }) => id));
  for (const { id, item } of shares) {
    session.say(summary(id, item));
    await decide(session, takeDown, id, createdAtOf(item));
  }
}

/** Returns the answer, so that the walk can end on `q`. */
export async function reportedPerson(session, code) {
  // Read again: an earlier step of the walk may have taken an item and its reports down.
  const person = (await readPeople(session.db)).find((one) => one.code === code);
  if (!person) return 's';
  session.say(`=== sharer code ${shownId(code)}\n${personReportsText(person.reports)}`);
  const reportedFrom = new Set(person.reports.map(({ id }) => id));
  const shares = await showShares(session, await sharesOf(session.db, code), reportedFrom);
  if (shares.length === 0) session.say(`No share carries this code now. "ban ${shownId(code)}" can still ban the uid behind it.`);
  const takes = shares.length > 0;
  const menu = `${takes ? '[t]ake all down ' : ''}[d]ismiss [s]kip [q]uit`;
  const prompt = `sharer code ${shownId(code)}, shares: ${shares.length}\n${menu}> `;
  const answer = await choose(session.ask, prompt, [...(takes ? ['t'] : []), 'd', 's', 'q']);
  if (answer === 't') await takeAllDown(session, code, shares);
  if (answer === 'd') await dismissShown(session, 'personReports', person.reports.slice(0, MAX_REPORTS));
  return answer;
}

export async function banCode(session, code) {
  const ids = await sharesOf(session.db, code);
  if (ids.length === 0) session.say('No share carries this code now.');
  await showShares(session, ids);
  await offerBans(session, code, ids);
  if (ids.length > 0) session.say('A ban removes nothing: take each share down.');
}
