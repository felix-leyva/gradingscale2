// The RTDB emulator over REST, sending the same HTTP the app will send.
import { readFile } from 'node:fs/promises';

const rulesFile = new URL('../../database.rules.json', import.meta.url);

function origin() {
  return `http://${process.env.FIREBASE_DATABASE_EMULATOR_HOST ?? '127.0.0.1:9000'}`;
}

/** Loads the committed rules into a namespace of its own, so test files can run in parallel. */
export async function loadRules(namespace, rules) {
  const body = rules ?? (await readFile(rulesFile, 'utf8'));
  for (let attempt = 1; ; attempt += 1) {
    const response = await fetch(`${origin()}/.settings/rules.json?ns=${namespace}`, {
      method: 'PUT',
      headers: { Authorization: 'Bearer owner' },
      body,
    });
    if (response.ok) return;
    // The emulator answers 404 now and then while several namespaces are being created at once.
    if (response.status !== 404 || attempt === 20) throw new Error(`Rules refused: ${response.status} ${await response.text()}`);
    await new Promise((resolve) => setTimeout(resolve, 100));
  }
}

const base64Url = (value) => Buffer.from(JSON.stringify(value)).toString('base64url');

/**
 * The kinds of session a case can send, as the claims of their ID token. A claim that is missing here is
 * missing in the token: Google and Apple accounts have to work without `email_verified`.
 */
const sessions = {
  signed: { provider: 'google.com' },
  googleUnverified: { provider: 'google.com', email_verified: false },
  apple: { provider: 'apple.com' },
  confirmed: { provider: 'password', email_verified: true },
  unconfirmed: { provider: 'password', email_verified: false },
  passwordWithoutClaim: { provider: 'password' },
  passwordTextClaim: { provider: 'password', email_verified: 'true' },
  anonymous: { provider: 'anonymous' },
};

/** Unsigned ID token the emulator accepts: a non-anonymous user needs no Auth at all. */
export function token(uid, session) {
  if (!sessions[session]) throw new Error(`Unknown session: ${session}`);
  const { provider, ...emailClaims } = sessions[session];
  const now = Math.floor(Date.now() / 1000);
  const claims = {
    iss: 'https://securetoken.google.com/demo-gradingscale',
    aud: 'demo-gradingscale',
    sub: uid,
    user_id: uid,
    iat: now,
    exp: now + 3600,
    ...emailClaims,
    firebase: { sign_in_provider: provider, identities: {} },
  };
  return `${base64Url({ alg: 'none', typ: 'JWT' })}.${base64Url(claims)}.`;
}

/** REST call as the app makes it; returns { status, body } so tests assert the refusal itself. */
export async function rtdb(method, path, { namespace, auth, body, query = {}, headers = {} }) {
  const url = new URL(path === '/' ? '/.json' : `${path}.json`, origin());
  url.searchParams.set('ns', namespace);
  if (auth) url.searchParams.set('auth', auth);
  for (const [name, value] of Object.entries(query)) url.searchParams.set(name, value);
  const response = await fetch(url, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await response.text();
  return { status: response.status, body: text ? JSON.parse(text) : null };
}

const owner = { Authorization: 'Bearer owner' };

/** Seeds state past the rules (Bearer owner), e.g. a rate entry 31 s old. */
export async function seed(namespace, path, value) {
  const response = await rtdb(value === null ? 'DELETE' : 'PUT', path, {
    namespace,
    headers: owner,
    body: value === null ? undefined : value,
  });
  if (response.status !== 200) throw new Error(`Seeding ${path} failed: ${response.status}`);
}

/** The view of the server the cases are written against; `suffix` keeps each case's users apart. */
export function emulatorClient(namespace, suffix) {
  const uid = (role) => `${role.toLowerCase()}-${suffix}`;
  return {
    uid,
    token: (role, session = 'signed') => token(uid(role), session),
    send: (method, path, options = {}) => rtdb(method, path, { namespace, auth: options.token, ...options }),
    seed: (path, value) => seed(namespace, path, value),
    peek: async (path) => (await rtdb('GET', path, { namespace, headers: owner })).body,
  };
}
