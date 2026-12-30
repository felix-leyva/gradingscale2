// Reports about a share which is gone or was replaced: nothing to take down and nobody to ban, only to dismiss.
import { read, reportsAbout } from './database.mjs';
import { choose, dismissShown } from './prompts.mjs';
import { earlierShare, MAX_REPORTS, reportsText, shownId } from './show.mjs';

/** Returns the answer, so that the walk can end on `q`. */
export async function reportedEarlier(session, id) {
  // Read at its turn: the walk waits for a person, and a takedown before this step removes the reports.
  const { earlier, gone } = await reportsAbout(session.db, id, await read(session.db, `reports/${id}`));
  if (earlier.length === 0) return 's';
  session.say(`--- ${shownId(id)}: reports about an earlier share (${earlierShare(gone)})\n${reportsText(earlier)}`);
  const answer = await choose(session.ask, `earlier share ${shownId(id)}\n[d]ismiss [s]kip [q]uit> `, ['d', 's', 'q']);
  if (answer === 'd') await dismissShown(session, 'reports', earlier.slice(0, MAX_REPORTS));
  return answer;
}
