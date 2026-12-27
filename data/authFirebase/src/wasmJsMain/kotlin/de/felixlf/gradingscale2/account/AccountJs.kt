@file:OptIn(ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2.account

import kotlin.js.Promise

/** The Auth of the app [name] with the default app's options; null if Firebase is not loaded or not configured. */
internal fun accountJsAuth(name: String): AccountJsAuth? = js(
    """{
        try {
            if (typeof firebase === 'undefined' || !firebase.auth || !firebase.apps.find(a => a.name === '[DEFAULT]')) return null;
            const app = firebase.apps.find(a => a.name === name) || firebase.initializeApp(firebase.app().options, name);
            const auth = app.auth();
            auth.useDeviceLanguage();
            return auth;
        } catch (e) {
            return null;
        }
    }""",
)

/**
 * Asks Google for the email only: `GoogleAuthProvider` would also ask for the profile, with name and picture.
 * Asks for the account every time: without it Google silently takes the one the browser knows.
 */
internal fun googleJsProvider(): JsAny = js(
    """{
        const provider = new firebase.auth.OAuthProvider('google.com');
        provider.addScope('email');
        provider.setCustomParameters({ prompt: 'select_account' });
        return provider;
    }""",
)

/**
 * The REST call, because the SDK's `updateProfile` sends a null name, which leaves the old one in place. The reload
 * brings the change to [user], and the new ID token no longer carries the name. A sign-in waits for this and the
 * queue of account calls with it, so the request, which unlike the SDK's has no limit of its own, gets one.
 */
internal fun removeJsProfile(auth: AccountJsAuth, user: AccountJsUser): Promise<JsAny?> = js(
    """user.getIdToken().then(idToken => {
        const emulator = auth.emulatorConfig;
        const server = emulator ? emulator.protocol + '://' + emulator.host + ':' + emulator.port + '/' : 'https://';
        const address = server + 'identitytoolkit.googleapis.com/v1/accounts:update?key=' + auth.app.options.apiKey;
        return fetch(address, {
            method: 'POST',
            signal: AbortSignal.timeout(10000),
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ idToken: idToken, deleteAttribute: ['DISPLAY_NAME', 'PHOTO_URL'] }),
        });
    }).then(response => {
        if (!response.ok) throw new Error('profile');
        return user.reload().then(() => user.getIdToken(true));
    })""",
)

internal fun passwordJsCredential(email: String, password: String): JsAny =
    js("firebase.auth.EmailAuthProvider.credential(email, password)")

/** Turns a rejection into a value, so nothing depends on how Wasm wraps a rejected promise. */
internal fun settle(promise: Promise<JsAny?>): Promise<JsOutcome> = js(
    """promise.then(v => ({ value: v }), e => ({
        code: String((e && e.code) || 'unknown'),
        email: e?.email ?? e?.customData?.email,
    }))""",
)
