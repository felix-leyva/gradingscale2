package de.felixlf.gradingscale2.account

/**
 * [code] is normalised (see [SdkFailureCodes]); never a message, which could quote input. [email] is set only when the
 * address has another way to sign in. Never log it.
 */
internal data class SdkFailure(val code: String, val email: String? = null)
