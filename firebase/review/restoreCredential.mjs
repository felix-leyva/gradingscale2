// What `restore.mjs`, `catalogue.mjs` and `switch.mjs` sign in with: a service-account key, or the person's own Google
// login. The other scripts take a key only (`keyIn`).
import { cert, refreshToken } from 'firebase-admin/app';
import { jsonOfCredentials, keyIn, Stop } from './review.mjs';
import { printable } from './show.mjs';

/** What `gcloud auth application-default login` writes and the token server needs. */
const LOGIN_FIELDS = ['client_id', 'client_secret', 'refresh_token'];
const LOGIN_COMMAND = 'gcloud auth application-default login --disable-quota-project';

const isText = (value) => typeof value === 'string' && value !== '';

function loginIn(file) {
  if (!LOGIN_FIELDS.every((field) => isText(file[field]))) {
    throw new Stop(`The login file is incomplete: it needs ${LOGIN_FIELDS.join(', ')}. Make it again with "${LOGIN_COMMAND}".`);
  }
  return { whose: 'your own Google login', isLogin: true, credential: refreshToken(file) };
}

function certified(key) {
  try {
    return cert(key);
  } catch {
    throw new Stop('The key file is not a complete service-account key: download a new one.');
  }
}

/**
 * Why the file is checked here: without a credential the SDK would look for others on this computer, so anything but
 * the two kinds is refused. `whose` is for the "Target" line, `isLogin` for calls which need a quota project then.
 */
export function credentialIn(path) {
  const file = jsonOfCredentials(path);
  if (file?.type === 'authorized_user') return loginIn(file);
  if (typeof file?.project_id !== 'string') {
    throw new Stop(`The file that GOOGLE_APPLICATION_CREDENTIALS names is neither a service-account key (it has no project_id) nor the login file of "${LOGIN_COMMAND}".`);
  }
  const key = keyIn(path);
  return { whose: `project ${printable(key.project_id)}`, isLogin: false, credential: certified(key) };
}
