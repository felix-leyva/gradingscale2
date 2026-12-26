// Anonymous users of the real check, counted before they exist and deleted with their own tokens only.
import { chmod, readFile, rename, writeFile } from 'node:fs/promises';
import { log, secret } from './redact.mjs';
import { retry } from './retry.mjs';

/** Six users were approved and #93 used one. */
export const USER_LIMIT = 5;

export function authApi({ apiKey, base, delays }) {
  const google = { accounts: 'https://identitytoolkit.googleapis.com', token: 'https://securetoken.googleapis.com' };
  if (base && !/^http:\/\/127\.0\.0\.1:\d+$/.test(base)) throw new Error('Refusing: a fake Auth server has to be local');
  secret(apiKey);

  /** No answer, or a server error: worth asking again. A refusal is an answer. */
  const again = (work) => retry(work, { delays, when: (error) => !error.status || error.status >= 500 });

  async function post(url, body, form) {
    const response = await fetch(`${url}?key=${apiKey}`, {
      method: 'POST',
      signal: AbortSignal.timeout(30_000),
      headers: { 'Content-Type': form ? 'application/x-www-form-urlencoded' : 'application/json' },
      body: form ? new URLSearchParams(body).toString() : JSON.stringify(body),
    });
    const value = await response.json();
    if (!response.ok) throw Object.assign(new Error(`Auth ${response.status}: ${value.error?.message}`), { status: response.status });
    return value;
  }

  const session = ({ idToken, refreshToken, uid, expiresIn }) => {
    secret(idToken);
    secret(refreshToken);
    return { idToken, refreshToken, uid, expiresAt: Date.now() + Number(expiresIn) * 1000 };
  };

  return {
    signUp: async () => {
      const made = await post(`${base ?? google.accounts}/v1/accounts:signUp`, { returnSecureToken: true });
      return session({ ...made, uid: made.localId });
    },
    refresh: async (refreshToken) => {
      secret(refreshToken);
      const made = await again(() => post(`${base ?? google.token}/v1/token`, { grant_type: 'refresh_token', refresh_token: refreshToken }, true));
      return session({ idToken: made.id_token, refreshToken: made.refresh_token, uid: made.user_id, expiresIn: made.expires_in });
    },
    /** With the user's own ID token; never an admin command. */
    remove: (idToken) => again(() => post(`${base ?? google.accounts}/v1/accounts:delete`, { idToken })),
  };
}

/** `s0-users.json`: how many users S0 ever made, and the refresh tokens of those not yet deleted. */
export function userStore(path) {
  const read = async () => {
    try {
      return JSON.parse(await readFile(path, 'utf8'));
    } catch (error) {
      if (error.code !== 'ENOENT') throw error;
      return { created: 0, users: {} };
    }
  };
  // Through a second file, so a kill in the middle of a write cannot lose the count.
  const write = async (state) => {
    await writeFile(`${path}.new`, JSON.stringify(state, null, 2), { mode: 0o600 });
    await chmod(`${path}.new`, 0o600);
    await rename(`${path}.new`, path);
  };
  return { read, write };
}

export async function createUser(auth, store, role) {
  const state = await store.read();
  if (state.created >= USER_LIMIT) throw new Error(`User limit reached: ${state.created} of ${USER_LIMIT}`);
  await store.write({ ...state, created: state.created + 1 });
  let user;
  try {
    user = await auth.signUp();
  } catch (error) {
    // An explicit refusal made no user; after a network failure nobody knows, so it stays counted.
    if (error.status >= 400 && error.status < 500) await store.write({ ...(await store.read()), created: state.created });
    throw error;
  }
  const now = await store.read();
  await store.write({ ...now, users: { ...now.users, [role]: { uid: user.uid, refreshToken: user.refreshToken } } });
  log('user-created', { role, count: now.created, limit: USER_LIMIT });
  return user;
}

export async function forgetUser(store, role) {
  const state = await store.read();
  const { [role]: gone, ...users } = state.users;
  await store.write({ ...state, users });
}
