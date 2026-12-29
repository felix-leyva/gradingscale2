@file:OptIn(ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2.account

import kotlin.js.Promise

internal external interface AccountJsUser : JsAny {
    val uid: String
    val email: String?
    val emailVerified: Boolean
    val isAnonymous: Boolean
    val displayName: String?
    val photoURL: String?
    val providerData: JsArray<AccountJsUserInfo>

    fun reauthenticateWithCredential(credential: JsAny): Promise<JsAny?>

    fun reauthenticateWithPopup(provider: JsAny): Promise<JsAny?>

    fun linkWithCredential(credential: JsAny): Promise<JsAny?>

    fun linkWithPopup(provider: JsAny): Promise<JsAny?>

    fun unlink(providerId: String): Promise<JsAny?>

    fun delete(): Promise<JsAny?>

    fun sendEmailVerification(): Promise<JsAny?>

    fun reload(): Promise<JsAny?>

    fun getIdToken(forceRefresh: Boolean): Promise<JsAny?>
}
