// The sign-in page of the computer app: Google in this browser, then, after the teacher's yes, the token to the app on
// this computer. Its Firebase app is its own and lives in memory, so whoever is signed in to the web app stays so.
import { callbackAddress, codeOf, readRequest, tokenOf } from './desktop-signin-request.js';
import { askGoogle } from './google-signin.js';
import { languageOf, signInTexts } from './page-texts.js';

const language = languageOf(navigator.languages);
const texts = signInTexts[language];

const element = (id) => document.getElementById(id);
const show = (id, isShown = true) => { element(id).hidden = !isShown; };
const say = (text) => { element('message').textContent = text; };
const fail = (text) => { element('error').textContent = text; };

const ERRORS = {
    'auth/popup-blocked': texts.popupBlocked,
    'auth/account-exists-with-different-credential': texts.accountExists,
    'auth/network-request-failed': texts.offline,
    'auth/user-disabled': texts.userDisabled,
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

/** The sentence with the address in bold where it says {email}. */
function sayWithEmail(sentence, email) {
    const address = document.createElement('strong');
    address.textContent = email;
    const [before, after] = sentence.split('{email}');
    element('message').replaceChildren(before, address, after);
}

/** What the teacher confirms: who is signed in here, and the code the app shows. */
function showConfirmation(email) {
    sayWithEmail(texts.signedInAs, email);
    show('google', false);
    show('confirm');
    show('other');
    element('note').textContent = texts.noteSignedIn;
}

// What goes to the app after its yes, from the last sign-in with Google.
let chosenToken;

const setBusy = (isBusy) => ['google', 'confirm', 'other'].forEach((id) => { element(id).disabled = isBusy; });

/** Only for a confirmation: the chosen Google account had no user here, so it is not the one of the app. */
function showWrongAccount(email) {
    sayWithEmail(texts.wrongAccount, email);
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
        if (!SILENT.includes(error.code)) fail(ERRORS[error.code] ?? texts.unexpected);
    }
}

async function signInToFirebase(auth, { idToken, rawNonce }, request) {
    // No click may send or leave while the account is looked up or deleted.
    setBusy(true);
    try {
        const credential = new firebase.auth.OAuthProvider('google.com').credential({ idToken, rawNonce });
        const result = await auth.signInWithCredential(credential);
        const email = result.user.email ?? texts.yourAccount;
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
        fail(texts.unexpectedStartAgain);
    }
}

function stop(reason) {
    show('code-box', false);
    say(reason);
}

/** The HTML has no text of its own: these are the ones which the first steps do not change. */
function showTexts() {
    document.documentElement.lang = language;
    document.title = texts.documentTitle;
    element('title').textContent = texts.title;
    say(texts.loading);
    element('code-label').textContent = texts.codeLabel;
    element('google').textContent = texts.google;
    element('confirm').textContent = texts.yes;
    element('other').textContent = texts.otherAccount;
    element('note').textContent = texts.note;
}

async function start() {
    showTexts();
    const request = readRequest(window.desktopSignInFragment ?? '');
    if (!request) {
        element('title').textContent = texts.titleOpenFromApp;
        return say(texts.openFromApp);
    }
    if (request.isConfirmation) {
        element('title').textContent = texts.titleConfirm;
        element('confirm').textContent = texts.yesConfirm;
    }
    element('code').textContent = await codeOf(request);
    show('code-box');
    show('note');
    const config = window.desktopSignInConfig;
    const clientId = config?.googleClientId?.trim();
    if (!clientId) return stop(texts.notSetUp);
    let auth;
    try {
        auth = await ownAuth(config);
    } catch {
        // The SDK did not load. The address is cleared already, so a reload is not enough.
        return stop(texts.notLoaded);
    }
    say(request.isConfirmation ? texts.signInConfirm : texts.signIn);
    const signIn = () => signInWithGoogle(auth, clientId, request);
    element('google').addEventListener('click', signIn);
    element('other').addEventListener('click', signIn);
    element('confirm').addEventListener('click', () => handOver(auth, request));
    element('google').disabled = false;
    show('google');
}

start();
