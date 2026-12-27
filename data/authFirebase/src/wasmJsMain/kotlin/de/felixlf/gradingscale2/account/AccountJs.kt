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

/** Turns a rejection into a value, so nothing depends on how Wasm wraps a rejected promise. */
internal fun settle(promise: Promise<JsAny?>): Promise<JsOutcome> = js(
    "promise.then(v => ({ value: v }), e => ({ code: String((e && e.code) || 'unknown') }))",
)
