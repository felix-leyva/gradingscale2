// Google's page in a window of its own, and the way of its answer back through google-return.html. The answer travels over
// a BroadcastChannel and not over window.opener, which Google's pages can cut.
import { WEB_STATE, encodeBase64Url, googleAddress, isEmailOnlyToken, nonceHashOf } from './google-signin-request.js';

const RETURN_ADDRESS = new URL('google-return.html', import.meta.url).href;
const LOOK_EVERY = 250;
const CLOSED_FOR = 1000;
const ATTEMPT_LIMIT = 5 * 60 * 1000;
const HAND_OVER_LIMIT = 10 * 1000;

const BROWSER = {
    open: () => window.open('about:blank', '_blank', 'popup,width=500,height=650'),
    channel: () => new BroadcastChannel('gradingscale-google'),
    hasFocus: () => document.hasFocus(),
    randomBytes: (size) => crypto.getRandomValues(new Uint8Array(size)),
    // Both give the function which stops them.
    clock: {
        now: () => performance.now(),
        every: (time, action) => { const id = setInterval(action, time); return () => clearInterval(id); },
        after: (time, action) => { const id = setTimeout(action, time); return () => clearTimeout(id); },
    },
};

const failure = (code) => Object.assign(new Error(code), { code: `auth/${code}` });

let cancelRunning = () => {};

/**
 * Asks Google for an ID token which carries the email only. Has to be called straight from the click: it opens the window
 * before anything asynchronous, or the browser blocks it. Rejects with a { code } in the Firebase SDK's spelling
 * ('auth/popup-blocked', 'auth/popup-closed-by-user', …), so that callers treat both alike. `seams` is for tests.
 */
export function askGoogle(clientId, seams = {}) {
    const { open, channel, hasFocus, randomBytes, clock } = { ...BROWSER, ...seams };
    cancelRunning();
    const popup = opened(open);
    if (!popup) return Promise.reject(failure('popup-blocked'));

    return new Promise((resolve, reject) => {
        const state = WEB_STATE + encodeBase64Url(randomBytes(32));
        const rawNonce = encodeBase64Url(randomBytes(32));
        const answers = channel();
        let nonceHash;
        let isOver = false;

        const end = () => {
            isOver = true;
            stopWatching();
            cancelRunning = () => {};
        };
        const giveUp = (code) => {
            end();
            answers.close();
            popup.close();
            reject(failure(code));
        };
        const stopWatching = watch(popup, { hasFocus, clock }, () => giveUp('popup-closed-by-user'));
        cancelRunning = () => giveUp('cancelled-popup-request');

        answers.onmessage = ({ data }) => {
            // Another tab's attempt.
            if (data?.state !== state) return;
            answers.postMessage({ taken: state });
            if (isOver) return;
            end();
            // The return page may still repeat itself until it has heard the reply.
            clock.after(HAND_OVER_LIMIT, () => answers.close());
            const code = refusalOf(data, { clientId, nonceHash });
            if (code) reject(failure(code)); else resolve({ idToken: data.idToken, rawNonce });
        };

        nonceHashOf(rawNonce).then((hash) => {
            if (isOver || popup.closed) return;
            nonceHash = hash;
            popup.location.replace(googleAddress({ clientId, returnAddress: RETURN_ADDRESS, state, nonceHash }));
        }).catch(() => { if (!isOver) giveUp('internal-error'); });
    });
}

/** For google-return.html: true as soon as the page which asked has the answer, false if none takes it. */
export function handOver(answer, seams = {}) {
    const { channel, clock } = { ...BROWSER, ...seams };
    return new Promise((resolve) => {
        const answers = channel();
        const send = () => answers.postMessage(answer);
        const end = (isTaken) => {
            stopRepeating();
            stopWaiting();
            answers.close();
            resolve(isTaken);
        };
        answers.onmessage = ({ data }) => { if (data?.taken === answer.state) end(true); };
        // Repeated, because the page which asked can be slow in the background.
        const stopRepeating = clock.every(LOOK_EVERY, send);
        const stopWaiting = clock.after(HAND_OVER_LIMIT, () => end(false));
        send();
    });
}

function opened(open) {
    try {
        return open();
    } catch {
        return null;
    }
}

/**
 * Calls `onGone` when the teacher has closed the window, or after the time limit. Closed counts only while this page has
 * the focus: if Google cuts the connection between the two windows, an open one says that it is closed.
 */
function watch(popup, { hasFocus, clock }, onGone) {
    const startedAt = clock.now();
    let closedSince = null;
    return clock.every(LOOK_EVERY, () => {
        const now = clock.now();
        closedSince = popup.closed && hasFocus() ? closedSince ?? now : null;
        const isClosed = closedSince !== null && now - closedSince >= CLOSED_FOR;
        if (isClosed || now - startedAt >= ATTEMPT_LIMIT) onGone();
    });
}

function refusalOf({ error, idToken }, attempt) {
    if (error) return error === 'access_denied' ? 'user-cancelled' : 'google-refused';
    return isEmailOnlyToken(idToken, attempt) ? null : 'google-token-refused';
}
