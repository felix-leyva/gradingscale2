// The email address behind a uid, for a statement of reasons.
import { printable } from './show.mjs';

const TIME_LIMIT_MS = 30_000;
const TIMEOUT = 'timeout';
const NO_ADDRESS = {
  anonymous: 'no address: an anonymous sign-in',
  gone: 'no address: there is no sign-in with this uid any more',
  none: 'no address: the sign-in has no email',
};

function addressIn(user) {
  const email = user.email ?? user.providerData.find((provider) => provider.email)?.email;
  if (email) return { kind: 'address', email, confirmed: user.emailVerified === true };
  return { kind: user.providerData.length === 0 ? 'anonymous' : 'none' };
}

/**
 * Never rejects. Why not `answered()`: it ends the process, and a slow sign-in service must not block a removal. Only
 * the code of an error is kept: its message can quote a value.
 */
export async function addressOf(auth, uid, limit = TIME_LIMIT_MS) {
  let timer;
  const late = new Promise((_, reject) => {
    timer = setTimeout(() => reject(Object.assign(new Error(), { code: TIMEOUT })), limit);
  });
  try {
    return addressIn(await Promise.race([auth.getUser(uid), late]));
  } catch (error) {
    const code = error?.code ?? error?.name;
    return code === 'auth/user-not-found' ? { kind: 'gone' } : { kind: 'failed', code };
  } finally {
    clearTimeout(timer);
  }
}

const foundIn = new WeakMap();

/**
 * As `addressOf`, asked once per uid in a run: `session` is the run. A failed lookup is asked again next time, except
 * after a timeout: a dead service must not cost the time limit at every share.
 */
export function knownAddressOf(session, uid, limit = TIME_LIMIT_MS) {
  if (!foundIn.has(session)) foundIn.set(session, new Map());
  const found = foundIn.get(session);
  if (!found.has(uid)) {
    found.set(uid, addressOf(session.auth, uid, limit).then((result) => {
      if (result.kind === 'failed' && result.code !== TIMEOUT) found.delete(uid);
      return result;
    }));
  }
  return found.get(uid);
}

/** Without an address there is nobody to send to; after a failed lookup there may be one. */
export const mayHaveAddress = ({ kind }) => kind === 'address' || kind === 'failed';

export function addressText(uid, found) {
  if (found.kind === 'address') return `address ${printable(found.email)}${found.confirmed ? '' : ' NOT CONFIRMED'}`;
  if (found.kind !== 'failed') return NO_ADDRESS[found.kind];
  return `address NOT looked up (${found.code}). Note the uid ${printable(uid)} now; after the takedown the database may not name it.`;
}
