@file:OptIn(ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2.account

/** One way to sign in that the user has. */
internal external interface AccountJsUserInfo : JsAny {
    val providerId: String
    val email: String?
}
