package de.felixlf.gradingscale2.account

/** [code] is normalised (see [SdkFailureCodes]); never a message, which could quote input. */
internal data class SdkFailure(val code: String)
