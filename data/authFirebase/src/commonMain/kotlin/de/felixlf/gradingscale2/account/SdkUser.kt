package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountProvider

internal data class SdkUser(
    val uid: String,
    val email: String?,
    val isEmailConfirmed: Boolean,
    val provider: AccountProvider,
)
