// The sign-in page of the computer app: Google in this browser, then, after the teacher's yes, the token to the app on
// this computer. Its Firebase app is its own and lives in memory, so whoever is signed in to the web app stays so.
import { callbackAddress, codeOf, readRequest, tokenOf } from './desktop-signin-request.js';
import { askGoogle } from './google-signin.js';

const element = (id) => document.getElementById(id);
const show = (id, isShown = true) => { element(id).hidden = !isShown; };
const say = (text) => { element('message').textContent = text; };
const fail = (text) => { element('error').textContent = text; };

const ERRORS = {
    'auth/popup-blocked': 'The sign-in window did not open. Try again. If it still does not open, allow pop-ups for this page.',
    'auth/account-exists-with-different-credential':
        'There is already an account for this email with another way to sign in. Use that way in the app.',
    'auth/network-request-failed': 'No internet connection. Check it and try again.',
    'auth/user-disabled': 'This account has been disabled.',
};
// The teacher closed the window: they know.
const SILENT = ['auth/popup-closed-by-user', 'auth/cancelled-popup-request', 'auth/user-cancelled'];

async function ownAuth(config) {
    const app = firebase.initializeApp(config, 'desktop-signin');
    const auth = app.auth();
    await auth.setPersistence(firebase.auth.Auth.Persistence.NONE);
    // For tests and development against the Auth emulator; a deployment's configuration has no such entry.
    if (config.authEmulatorUrl) auth.useEmulator(config.authEmulatorUrl);
    return auth;
}

/** What the teacher confirms: who is signed in here, and the code the app shows. */
function showConfirmation(email) {
    const address = document.createElement('strong');
    address.textContent = email;
    element('message').replaceChildren(
        'You are signed in here as ', address, '. Go on only if the app on this computer shows the same code.',
    );
    show('google', false);
    show('confirm');
    show('other');
    element('note').textContent = 'Did not start this from the app? Close this page; nothing happens. This page does not '
        + 'keep you signed in. If the next page cannot be reached, the app has stopped waiting: start again there.';
}

// What goes to the app after its yes, from the last sign-in with Google.
let chosenToken;

const setBusy = (isBusy) => ['google', 'confirm', 'other'].forEach((id) => { element(id).disabled = isBusy; });

/** Only for a confirmation: the chosen Google account had no user here, so it is not the one of the app. */
function showWrongAccount(email) {
    const address = document.createElement('strong');
    address.textContent = email;
    element('message').replaceChildren(address, ' is not the account you use in the app. Sign in with that one.');
    show('google', false);
    show('confirm', false);
    show('other');
    element('other').focus();
}

async function signInWithGoogle(auth, clientId, request) {
    fail('');
    try {
        // Straight from the click, or the browser blocks the window.
        const proof = await askGoogle(clientId);
        const { email, token } = await signInToFirebase(auth, proof, request);
        chosenToken = token;
        if (token === null) return showWrongAccount(email);
        showConfirmation(email);
        element('confirm').focus();
    } catch (error) {
        if (!SILENT.includes(error.code)) fail(ERRORS[error.code] ?? 'Something went wrong. Try again.');
    }
}

async function signInToFirebase(auth, { idToken, rawNonce }, request) {
    // No click may send or leave while the account is looked up or deleted.
    setBusy(true);
    try {
        const credential = new firebase.auth.OAuthProvider('google.com').credential({ idToken, rawNonce });
        const result = await auth.signInWithCredential(credential);
        const email = result.user.email ?? 'your Google account';
        return { email, token: await tokenOf(result, request) };
    } finally {
        setBusy(false);
    }
}

async function handOver(auth, request) {
    element('confirm').disabled = true;
    element('other').disabled = true;
    try {
        const address = await callbackAddress(request, chosenToken);
        await auth.signOut();
        location.replace(address);
    } catch {
        fail('Something went wrong. Start again in the app.');
    }
}

function stop(reason) {
    show('code-box', false);
    say(reason);
}

async function start() {
    const request = readRequest(window.desktopSignInFragment ?? '');
    if (!request) {
        element('title').textContent = 'Open this page from the app';
        return say('To sign in, start in the app on your computer and choose “Continue with Google” there.');
    }
    if (request.isConfirmation) {
        element('title').textContent = 'Confirm it is you in the computer app?';
        element('confirm').textContent = 'Yes, confirm in the app';
    }
    element('code').textContent = await codeOf(request);
    show('code-box');
    show('note');
    const config = window.desktopSignInConfig;
    const clientId = config?.googleClientId?.trim();
    if (!clientId) return stop('Sign-in is not set up on this website.');
    let auth;
    try {
        auth = await ownAuth(config);
    } catch {
        // The SDK did not load. The address is cleared already, so a reload is not enough.
        return stop('Sign-in could not be loaded. Check your internet connection and start again in the app.');
    }
    say(request.isConfirmation
        ? 'Sign in with the Google account you use in the app, then check that the app shows the same code.'
        : 'Sign in with Google, then check that the app on this computer shows the same code.');
    const signIn = () => signInWithGoogle(auth, clientId, request);
    element('google').addEventListener('click', signIn);
    element('other').addEventListener('click', signIn);
    element('confirm').addEventListener('click', () => handOver(auth, request));
    element('google').disabled = false;
    show('google');
}

start();
