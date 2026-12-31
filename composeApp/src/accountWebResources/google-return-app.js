// The way of Google's answer from the return page to the Android app (#279). No DOM, so that Node can test it.
// The app's side: GoogleReturnActivity in androidApp's manifest (host and path) and GoogleAttempt (the start of the state).
import { readAnswer } from './google-signin-request.js';

/** Marks the attempts of the app, which have to leave the browser. */
export const APP_STATE = 'app.';

// https, because Chrome gives every custom scheme to any app which asked for it in its own tab, whatever the package says.
// Nobody can own a name below .invalid, so no server ever gets the answer.
const APP_TARGET = 'google-return.invalid/answer';
const RELEASED_APP = 'de.felixlf.gradingscale';
const DEVELOPMENT_APP = 'de.felixlf.gradingscale.dev';
const THIS_COMPUTER = ['localhost', '127.0.0.1'];

/**
 * The address which gives the answer to our app and to no other; null for an answer which the app did not ask for.
 * The public page never names the development app: anybody could give an app of theirs that id.
 */
export function appAddress(fragment, hostname) {
    const answer = readAnswer(fragment);
    if (!answer?.state.startsWith(APP_STATE)) return null;
    const { state, idToken, error } = answer;
    const parameters = new URLSearchParams(error ? { state, error } : { state, id_token: idToken });
    const app = THIS_COMPUTER.includes(hostname) ? DEVELOPMENT_APP : RELEASED_APP;
    return `intent://${APP_TARGET}?${parameters}#Intent;scheme=https;package=${app};end`;
}
