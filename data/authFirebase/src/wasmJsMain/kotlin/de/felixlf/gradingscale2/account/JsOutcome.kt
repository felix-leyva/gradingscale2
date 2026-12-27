@file:OptIn(ExperimentalWasmJsInterop::class)

package de.felixlf.gradingscale2.account

/** A settled promise: [code] is null when it was fulfilled with [value]. [email] is what some rejections name. */
internal external interface JsOutcome : JsAny {
    val value: JsAny?
    val code: String?
    val email: String?
}
