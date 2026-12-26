// The real run happens once: a transient failure must not cost it.
import { describeError, log } from './redact.mjs';

export const sleep = (millis) => new Promise((resolve) => setTimeout(resolve, millis));

export async function retry(work, { attempts = 3, delays = [2_000, 8_000], when = () => true } = {}) {
  for (let attempt = 1; ; attempt += 1) {
    try {
      return await work();
    } catch (error) {
      if (attempt >= attempts || !when(error)) throw error;
      log('retry', { attempt, error: describeError(error) });
      await sleep(delays[Math.min(attempt - 1, delays.length - 1)]);
    }
  }
}
