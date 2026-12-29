// The questions and writes which more than one walk of the review needs.
import { dismiss } from './people.mjs';
import { printable } from './show.mjs';

/** A reason to end the run which is the script's own text, so it is printed as it is. */
export class Stop extends Error {}

export async function choose(ask, prompt, choices) {
  let answer;
  do answer = await ask(prompt);
  while (answer !== null && !choices.includes(answer));
  return answer ?? 'q';
}

/** Only `y` is yes: the end of the input is not. */
export const isYes = async (ask, question) => (await ask(`${question} [y/N]> `)) === 'y';

/**
 * For a ban question, which a takedown can follow whatever the answer: only a typed answer declines. Ctrl-C and
 * Ctrl-D end the input, and that ends the run.
 */
export async function answersBan(ask, question) {
  const answer = await ask(`${question} [y/N]> `);
  if (answer === null) throw new Stop('The input ended at a ban question: the run stops here and writes nothing more.');
  return answer === 'y';
}

/** Returns whether the action was done. `then` says what to run after a failure. */
export async function decide({ db, say, confirm, inputEnded }, action, id, createdAt, then = '"list" shows what is there now.') {
  await confirm();
  // Ctrl-C while no question is open only closes the input, so the run has to look before it writes.
  if (inputEnded?.()) throw new Stop('The input was closed: the run stops here and writes nothing more.');
  try {
    const result = await action(db, id, createdAt);
    say(result === 'done' ? 'Done.' : 'Changed meanwhile: nothing was written. Run again to see it.');
    return result === 'done';
  } catch (error) {
    say(`Failed: ${printable(error.message)}. ${then}`);
    return false;
  }
}

/** `shown` are the reports which were printed: one which was not stays. */
export async function dismissShown({ db, say, confirm }, node, shown) {
  await confirm();
  const removed = await dismiss(db, node, shown);
  const kept = shown.length - removed;
  const since = `written anew since ${kept === 1 ? 'it was' : 'they were'} shown`;
  say(`Dismissed: ${removed}.${kept > 0 ? ` Kept ${kept}, ${since}.` : ''}`);
}
