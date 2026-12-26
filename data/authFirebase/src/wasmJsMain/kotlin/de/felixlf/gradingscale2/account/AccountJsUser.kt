@file:OptIn(ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2.account

import kotlin.js.Promise

internal external interface AccountJsUser : JsAny {
    val uid: String
    val email: String?
    val emailVerified: Boolean
    val isAnonymous: Boolean

    fun sendEmailVerification(): Promise<JsAny?>

    fun reload(): Promise<JsAny?>

    fun getIdToken(forceRefresh: Boolean): Promise<JsAny?>
}
