// `--short-expiry`, for a rehearsal only. The emulator neither expires a token nor revokes a stream, so both
// are made up here, and every line of the real run that waits for them is executed before it happens once.
export const SHORT_MINUTE = 1_000;

/** A rehearsal can only reach loopback (the guard of `target`), so this is what keeps the hook off a real one. */
export function checkShortExpiry(options) {
  if (!options['short-expiry']) return;
  if (!options.rehearse) throw new Error('--short-expiry is for a rehearsal only: nothing was changed');
  if (!options.agents) throw new Error('--short-expiry needs listeners to revoke: give --agents');
}

/** The kept copy of the first token is made to run out in seconds, and to be refused like an expired one. */
export function expireSoon(t0) {
  t0.expiresAt = Date.now() + 5_000;
  t0.idToken = 'expired-by-the-rehearsal';
}

/** Tells the control server what a listener would: it takes the same way in as a real report. */
export async function revokeSynthetically(agents, platforms) {
  for (const platform of platforms) {
    const report = { platform, generation: agents.current(platform), what: 'auth_revoked', detail: 'synthetic, made by the rehearsal' };
    await fetch(`http://127.0.0.1:${agents.port}/report`, { method: 'POST', body: JSON.stringify(report) });
  }
}
