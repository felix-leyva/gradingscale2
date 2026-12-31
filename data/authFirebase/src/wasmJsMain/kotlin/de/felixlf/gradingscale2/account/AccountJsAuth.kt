@file:OptIn(ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2.account

import kotlin.js.Promise

/** `firebase.auth()` of the compat SDK, loaded from the CDN. */
internal external interface AccountJsAuth : JsAny {
    val currentUser: AccountJsUser?

    fun onAuthStateChanged(callback: (AccountJsUser?) -> Unit): () -> Unit

    fun createUserWithEmailAndPassword(email: String, password: String): Promise<JsAny?>

    fun signInWithEmailAndPassword(email: String, password: String): Promise<JsAny?>

    fun signInWithCredential(credential: JsAny): Promise<JsAny?>

    fun sendPasswordResetEmail(email: String): Promise<JsAny?>

    fun signOut(): Promise<JsAny?>
}
