// Ending a child process without waiting for one that is already gone, or for one that ignores SIGTERM.
import { sleep } from './retry.mjs';

/** A process ended by a signal has no exit code, so both have to be looked at. */
export const running = (child) => child.pid !== undefined && child.exitCode === null && child.signalCode === null;

export function ended(child) {
  return new Promise((resolve) => {
    if (!running(child)) return resolve();
    child.once('exit', resolve);
    child.once('error', resolve);
  });
}

/** `patience` is how long it may take to leave by itself before it is told to. */
export async function endProcess(child, { patience = 0, term = 10_000 } = {}) {
  const within = (millis) => Promise.race([ended(child), sleep(millis)]);
  if (patience) await within(patience);
  if (running(child)) {
    child.kill('SIGTERM');
    await within(term);
  }
  if (running(child)) {
    child.kill('SIGKILL');
    await within(5_000);
  }
}
