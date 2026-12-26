package de.felixlf.gradingscale2.entities.models.account

data class Account(
    val uid: String,
    val email: String?,
    val provider: AccountProvider,
    val isEmailConfirmed: Boolean,
)
