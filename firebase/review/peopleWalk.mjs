// What the owner is shown and asked about one sharer code, and the questions of a ban.
import { createdAtOf, read, takeDown } from './database.mjs';
import { noteBan, noteRemoval } from './notice.mjs';
import { ban, readPeople, sharesOf, suspects } from './people.mjs';
import { answersBan, choose, decide, dismissShown, isYes } from './prompts.mjs';
import { date, described, MAX_REPORTS, personReportsText, printable, shownId, summary } from './show.mjs';

/**
 * One question for each uid, with the places which name it: an owner may name another teacher's uid. `shares` (each
 * `{ id, item }`) are those which led here: a statement of reasons lists them.
 */
export async function offerBans(session, code, shares) {
  const { db, ask, say, confirm } = session;
  const { uids, notes } = await suspects(db, code, shares.map(({ id }) => id));
  for (const note of notes) say(note);
  if (uids.size === 0) return say('Nobody to ban.');
  for (const [uid, places] of uids) {
    await noteBan(session, code, uid, shares);
    if (!(await answersBan(ask, `Ban ${printable(uid)}, named by ${places.join(' and ')}?`))) continue;
    await confirm();
    await ban(db, uid);
    say(`Banned: ${printable(uid)}`);
  }
}

/**
 * A takedown of one share removes the reports about its sharer which were sent from it. They are printed first: a code
 * without another report leaves the queue, while its other shares stay online.
 */
export async function noteRemovedReports({ db, say }, id, code) {
  const person = (await readPeople(db)).find((one) => one.code === code);
  const sent = person?.reports.filter((report) => report.id === id) ?? [];
  if (sent.length === 0) return;
  const others = (await sharesOf(db, code)).filter((other) => other !== id).length;
  const rest = `Other shares with code ${shownId(code)}: ${others}. "ban ${shownId(code)}" lists them.`;
  say(`${personReportsText(sent)}\nThe takedown of ${shownId(id)} removes these. ${rest}`);
}

/** Prints and returns the shares of `code`: those named in `full` with their content, the others in one line. */
async function showShares({ db, say }, code, ids, full = new Set()) {
  const shares = [];
  for (const id of ids) {
    const item = await read(db, `items/${id}`);
    // The id may have been freed and used by somebody else since the ids were collected.
    if (item?.meta?.by !== code) continue;
    const owner = await read(db, `owners/${id}`);
    const line = `--- ${printable(item?.type)} ${date(item?.createdAt)} ${summary(id, item)}`;
    say(`${full.has(id) ? described(id, item).text : line}\nowner: ${owner === null ? 'none' : printable(owner)}`);
    shares.push({ id, item });
  }
  return shares;
}

async function takeAllDown(session, code, shares, reported) {
  await noteRemoval(session, code, shares);
  if (!(await isYes(session.ask, `Take down all ${shares.length} shares of ${shownId(code)}?`))) return;
  // A takedown removes owners/{id}, so the bans are offered while the owners are there.
  await offerBans(session, code, shares);
  // A takedown removes the reports sent from its share, and a code is listed only while a report names it: the shares
  // with such a report go last, and stay when an earlier takedown was not done.
  const reportedLast = [...shares].sort((a, b) => Number(reported.has(a.id)) - Number(reported.has(b.id)));
  const left = [];
  for (const { id, item } of reportedLast) {
    session.say(summary(id, item));
    const kept = left.length > 0 && reported.has(id);
    if (kept) session.say('Kept: its report keeps the code listed. Run "reports" again.');
    if (kept || !(await decide(session, takeDown, id, createdAtOf(item), 'Run "reports" again.'))) left.push(id);
  }
  if (left.length > 0) session.say(`Not removed: ${left.map(shownId).join(' ')}. Take these lines out before you send.`);
}

/** Returns the answer, so that the walk can end on `q`. */
export async function reportedPerson(session, code) {
  // Read again: an earlier step of the walk may have taken an item and its reports down.
  const person = (await readPeople(session.db)).find((one) => one.code === code);
  if (!person) return 's';
  session.say(`=== sharer code ${shownId(code)}\n${personReportsText(person.reports)}`);
  const reportedFrom = new Set(person.reports.map(({ id }) => id));
  const shares = await showShares(session, code, await sharesOf(session.db, code), reportedFrom);
  if (shares.length === 0) session.say(`No share carries this code now. "ban ${shownId(code)}" can still ban the uid behind it.`);
  const takes = shares.length > 0;
  const menu = `${takes ? '[t]ake all down ' : ''}[d]ismiss [s]kip [q]uit`;
  const prompt = `sharer code ${shownId(code)}, shares: ${shares.length}\n${menu}> `;
  const answer = await choose(session.ask, prompt, [...(takes ? ['t'] : []), 'd', 's', 'q']);
  if (answer === 't') await takeAllDown(session, code, shares, reportedFrom);
  if (answer === 'd') await dismissShown(session, 'personReports', person.reports.slice(0, MAX_REPORTS));
  return answer;
}

export async function banCode(session, code) {
  const shares = await showShares(session, code, await sharesOf(session.db, code));
  if (shares.length === 0) session.say('No share carries this code now.');
  await offerBans(session, code, shares);
  if (shares.length > 0) session.say('A ban removes nothing: take each share down.');
}
