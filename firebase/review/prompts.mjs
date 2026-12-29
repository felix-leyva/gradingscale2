// The questions and writes which more than one walk of the review needs.
import { dismiss } from './people.mjs';
import { printable } from './show.mjs';

export async function choose(ask, prompt, choices) {
  let answer;
  do answer = await ask(prompt);
  while (answer !== null && !choices.includes(answer));
  return answer ?? 'q';
}

/** Only `y` is yes: the end of the input is not. */
export const isYes = async (ask, question) => (await ask(`${question} [y/N]> `)) === 'y';

export async function decide({ db, say, confirm }, action, id, createdAt) {
  await confirm();
  try {
    const result = await action(db, id, createdAt);
    say(result === 'done' ? 'Done.' : 'Changed meanwhile: nothing was written. Run again to see it.');
  } catch (error) {
    say(`Failed: ${printable(error.message)}. "list" shows what is there now.`);
  }
}

/** `shown` are the reports which were printed: one which was not stays. */
export async function dismissShown({ db, say, confirm }, node, shown) {
  await confirm();
  await dismiss(db, node, shown);
  say(`Dismissed: ${shown.length}.`);
}
