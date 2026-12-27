// What the address of /desktop-signin carries and what goes back to the app. No DOM here, so that Node can test it.
// The app's side is data/authFirebase/src/jvmMain/.../account/browser: change both together.

const BASE64URL = /^[A-Za-z0-9_-]+$/;
const utf8 = (text) => new TextEncoder().encode(text);

const encode = (bytes) => btoa(String.fromCharCode(...new Uint8Array(bytes)))
    .replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '');

const decode = (text) => Uint8Array.from(atob(text.replaceAll('-', '+').replaceAll('_', '/')), (c) => c.charCodeAt(0));

/** Null unless the fragment names a numeric port above 1023, a state and a key. The host is never taken from it. */
export function readRequest(fragment) {
    const parameters = new URLSearchParams(fragment.replace(/^#/, ''));
    const [port, state, publicKey] = ['port', 'state', 'key'].map((name) => parameters.get(name) ?? '');
    const isPort = /^[0-9]{4,5}$/.test(port) && Number(port) >= 1024 && Number(port) <= 65535;
    if (!isPort || !BASE64URL.test(state) || !BASE64URL.test(publicKey)) return null;
    return { port: Number(port), state, publicKey, isConfirmation: parameters.get('confirm') === '1' };
}

/**
 * The token for the app after Google. A confirmation is about an account which exists, so one that this sign-in has just
 * created is not it: it is deleted again, and the app then refuses its token.
 */
export async function tokenOf({ user, additionalUserInfo }, { isConfirmation }) {
    const { refreshToken } = user;
    // If the deletion fails, an empty account stays; the app still refuses it, because it is another one.
    if (isConfirmation && additionalUserInfo?.isNewUser) await user.delete().catch(() => {});
    return refreshToken;
}

/** The four digits which the app shows too. */
export async function codeOf({ publicKey, state }) {
    const digest = await crypto.subtle.digest('SHA-256', utf8(`${publicKey}.${state}`));
    const digits = String(new DataView(digest).getUint32(0) % 10000).padStart(4, '0');
    return `${digits.slice(0, 2)} ${digits.slice(2)}`;
}

/** The app's address on this computer, with the token readable only by the app which made this request. */
export async function callbackAddress({ port, state, publicKey }, refreshToken) {
    const appKey = await crypto.subtle.importKey('spki', decode(publicKey), { name: 'RSA-OAEP', hash: 'SHA-256' }, false, ['encrypt']);
    const tokenKey = await crypto.subtle.generateKey({ name: 'AES-GCM', length: 256 }, true, ['encrypt']);
    const iv = crypto.getRandomValues(new Uint8Array(12));
    const data = await crypto.subtle.encrypt({ name: 'AES-GCM', iv, additionalData: utf8(state) }, tokenKey, utf8(refreshToken));
    const wrappedKey = await crypto.subtle.encrypt({ name: 'RSA-OAEP' }, appKey, await crypto.subtle.exportKey('raw', tokenKey));
    const answer = new URLSearchParams({ state, key: encode(wrappedKey), iv: encode(iv), data: encode(data) });
    return `http://127.0.0.1:${port}/callback#${answer}`;
}
