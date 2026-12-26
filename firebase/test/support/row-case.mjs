// A case whose attempts each send one new row of every collection, one of them changed.
import { acceptance, refusal } from './runner.mjs';
import { batch, family, push } from './sync.mjs';

async function send(client, attempts, result) {
  const results = [];
  for (const [what, collection, options] of attempts) {
    const response = await push(client, 'A', await batch(client, 'A', family().rows({ [collection]: options })));
    results.push(result(`${collection}: ${what}`, response));
  }
  return results;
}

/** `faults` and `controls` are lists of [what, collection, options of `upsert`]. */
export const rowCase = (group, name, faults, controls) => ({
  group,
  name,
  real: null,
  refused: (client) => send(client, faults, refusal),
  control: (client) => send(client, controls, acceptance),
});
