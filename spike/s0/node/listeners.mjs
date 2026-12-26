// How the control server keeps the listeners on a stream until the server revokes it.
import { describeError, log } from './redact.mjs';
import { sleep } from './retry.mjs';

/** Per platform and token: drops under the first one leave all attempts of the refreshed one. */
const REOPENS = 5;
const DROP_DELAY = 15_000;

/**
 * Before the listeners see any user: each platform has to run and to get an answer from the instance, a
 * refusal included. It is read without a token, so nothing has to exist yet.
 */
export async function reachInstance(agents, platforms, urlFor, patience = 90_000) {
  const silent = await agents.waitForPolls(platforms, patience);
  if (silent.length) throw new Error(`These listeners never started: ${silent}`);
  const generations = agents.connect(urlFor);
  const answered = (event) => event.generation === generations[event.platform]
    && (event.what === 'put' || (event.what === 'error' && event.detail.includes('status=401')));
  const missing = await agents.waitForEach(platforms, answered, patience);
  if (missing.length) throw new Error(`No answer from the instance on: ${missing}`);
  agents.connect(() => null);
}

/**
 * Reopens a revoked stream with a refreshed token, and any stream that drops while its own token is valid with
 * that token. Returns the test for the report that counts: a `put` of a stream opened with a refreshed token.
 */
export function keepListening({ agents, oldUrl, expiresAt, freshStream, now = Date.now, pause = sleep }) {
  const first = {};
  const refreshed = {};
  const renewed = {};
  function open(platform, stream) {
    const generation = agents.connect(stream.urlFor, [platform])[platform];
    if (stream === refreshed[platform]) (renewed[platform] ??= new Set()).add(generation);
  }
  async function react({ platform, generation, what }) {
    if (what === 'auth_revoked') {
      refreshed[platform] = { ...(await freshStream()), drops: 0 };
      return open(platform, refreshed[platform]);
    }
    const ended = (kind) => agents.events.some((e) => e.platform === platform && e.generation === generation && e.what === kind);
    if (what !== 'stream-over' || ended('auth_revoked') || ended('cancel')) return;
    first[platform] ??= { urlFor: oldUrl, expiresAt, drops: 0 };
    const stream = renewed[platform]?.has(generation) ? refreshed[platform] : first[platform];
    if (now() >= stream.expiresAt || stream.drops >= REOPENS) return;
    stream.drops += 1;
    log('reconnect', { platform, reason: 'stream ended before its token expired', times: stream.drops });
    // Longer each time: a network that is away for a moment must not use up every attempt at once.
    await pause(stream.drops * DROP_DELAY);
    // The wait may have outlived the token, or the platform may have been given another stream meanwhile.
    if (now() < stream.expiresAt && agents.current(platform) === generation) open(platform, stream);
  }
  // Called from the control server: an error that escaped here would end the run.
  agents.onReport((report) => react(report).catch((error) => log('reconnect', { platform: report.platform, error: describeError(error) })));
  return (event) => event.what === 'put' && Boolean(renewed[event.platform]?.has(event.generation));
}
