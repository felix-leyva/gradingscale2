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
 * The id of Google's OAuth web client, which firebase-config.js names beside Firebase's own options. Null also for a blank
 * one: then there is no Google button, and never Firebase's own page instead (#279).
 */
internal fun googleJsClientId(auth: AccountJsAuth): String? = js("String(auth.app.options.googleClientId ?? '').trim() || null")

/**
 * Adds the script which asks Google. Not in index.html, because that is in every build and the file only in one with
 * accounts. Adding it again after a failed load tries again (seen in Chromium only), and does nothing if it is there.
 */
internal fun loadGoogleJs(): Unit = js(
    """{
        if (window.gradingScaleGoogle) return;
        const script = document.createElement('script');
        script.type = 'module';
        script.src = 'google-signin-app.js';
        document.head.append(script);
    }""",
)

internal fun isGoogleJsLoaded(): Boolean = js("Boolean(window.gradingScaleGoogle)")

/** Opens Google's page before it returns, so call it straight from the click. The proof is for [googleJsCredential]. */
internal fun askGoogleJs(clientId: String): Promise<JsAny?> = js("window.gradingScaleGoogle.askGoogle(clientId)")

/**
 * From what [askGoogleJs] gives: the ID token was checked there, so it says nothing about the person but the email. Made
 * within the promise, so that an exception of the SDK is a rejection.
 */
internal fun googleJsCredential(proof: Promise<JsAny?>): Promise<JsAny?> = js(
    """proof.then(({ idToken, rawNonce }) => new firebase.auth.OAuthProvider('google.com').credential({ idToken, rawNonce }))""",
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
