// What this site asks Google and what it takes from the answer (#279): only the email may reach Firebase, so the token is
// checked here first. No DOM, so that Node can test it. The cases are in composeApp/web-tests/google-answers.json.

/** Marks the attempts of this site's own pages, so that google-return.html knows who waits for the answer. */
export const WEB_STATE = 'web.';

const GOOGLE_PAGE = 'https://accounts.google.com/o/oauth2/v2/auth';
const ISSUERS = ['https://accounts.google.com', 'accounts.google.com'];
// Forbidden claims, not allowed ones: a new technical claim of Google must not lock everybody out.
const PERSONAL_CLAIMS = ['name', 'given_name', 'family_name', 'picture', 'profile'];
const BASE64URL = /^[A-Za-z0-9_-]+$/;

/** Without padding. */
export const encodeBase64Url = (bytes) => btoa(String.fromCharCode(...new Uint8Array(bytes)))
    .replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '');

export const decodeBase64Url = (text) => {
    if (!BASE64URL.test(text)) throw new Error('not base64url');
    return Uint8Array.from(atob(text.replaceAll('-', '+').replaceAll('_', '/')), (c) => c.charCodeAt(0));
};

/** The caller hashes the nonce: that is asynchronous, and the window has to open before. */
export function googleAddress({ clientId, returnAddress, state, nonceHash }) {
    const parameters = new URLSearchParams({
        client_id: clientId,
        redirect_uri: returnAddress,
        response_type: 'id_token',
        scope: 'openid email',
        state,
        nonce: nonceHash,
        // Without it Google silently takes the account which the browser knows.
        prompt: 'select_account',
    });
    return `${GOOGLE_PAGE}?${parameters}`;
}

/** The form in which Firebase documents the hash of a raw nonce: SHA-256 in small hexadecimal digits. */
export async function nonceHashOf(rawNonce) {
    const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(rawNonce));
    return Array.from(new Uint8Array(digest), (byte) => byte.toString(16).padStart(2, '0')).join('');
}

/** Null for anything which is not an answer of Google; `error` instead of `idToken` when Google or the teacher refused. */
export function readAnswer(fragment) {
    const parameters = new URLSearchParams(fragment.replace(/^#/, ''));
    const [state, idToken, error] = ['state', 'id_token', 'error'].map((name) => parameters.get(name));
    if (!state) return null;
    if (error) return { state, error };
    return idToken ? { state, idToken } : null;
}

/** The answer for a page of this site; null also for one which another app asked for, so it never gets to a page. */
export function readWebAnswer(fragment) {
    const answer = readAnswer(fragment);
    return answer?.state.startsWith(WEB_STATE) ? answer : null;
}

/**
 * Whether the token is the answer to this attempt and says nothing about the person but the email. No signature check: the
 * token comes from Google's page over this attempt, and Firebase checks the signature.
 */
export function isEmailOnlyToken(idToken, { clientId, nonceHash }) {
    const claims = claimsOf(idToken);
    return claims !== null
        && ISSUERS.includes(claims.iss)
        && claims.aud === clientId
        && claims.nonce === nonceHash
        && !PERSONAL_CLAIMS.some((claim) => Object.hasOwn(claims, claim));
}

function claimsOf(idToken) {
    const parts = idToken.split('.');
    if (parts.length !== 3) return null;
    try {
        const claims = JSON.parse(new TextDecoder('utf-8', { fatal: true }).decode(decodeBase64Url(parts[1])));
        return claims instanceof Object && !Array.isArray(claims) ? claims : null;
    } catch {
        return null;
    }
}
