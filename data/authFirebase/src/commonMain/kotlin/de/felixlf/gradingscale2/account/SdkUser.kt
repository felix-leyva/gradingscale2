package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.SignInMethod

internal data class SdkUser(
    val uid: String,
    val email: String?,
    val isEmailConfirmed: Boolean,
    val provider: AccountProvider,
    /** Whether the user has a name or a picture, which the app removes: an account keeps only its email (#279). */
    val hasProfile: Boolean,
    val methods: List<SignInMethod>,
)
