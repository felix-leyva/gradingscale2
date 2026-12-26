// The view of the server the rule cases are written against (see firebase/test/support), for the
// real instance: every user is anonymous, and seeding and reading past the rules go through the CLI.
import { SHARED } from '../../../firebase/test/support/sharing.mjs';
import { log } from './redact.mjs';

export function realClient({ database, sessions }) {
  const state = { rules: 'unmodified' };

  async function send(method, path, { token, body, query = {} } = {}) {
    const response = await fetch(database.rest(path, token ? { ...query, auth: token } : query), {
      method,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal: AbortSignal.timeout(60_000),
    });
    const text = await response.text();
    let parsed = text;
    try {
      parsed = text ? JSON.parse(text) : null;
    } catch {
      log('not-json', { status: response.status, text: text.slice(0, 200) });
    }
    return { status: response.status, body: parsed };
  }

  return {
    state,
    get signedInAvailable() {
      return false;
    },
    uid: (role) => sessions.get(role).uid,
    token: (role) => sessions.get(role).idToken,
    send,
    seed: (path, value) => {
      const allowed = ['/config', '/accountState', '/users', SHARED].some((root) => path === root || path.startsWith(`${root}/`));
      if (!allowed) throw new Error(`Refusing to seed ${path}`);
      return database.set(path, value);
    },
    peek: (path) => database.get(path),
  };
}
