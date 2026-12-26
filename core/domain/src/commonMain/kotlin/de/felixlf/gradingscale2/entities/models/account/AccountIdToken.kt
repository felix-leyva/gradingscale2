package de.felixlf.gradingscale2.entities.models.account

/** Not a data class: the token must not show up in toString(). Carries the uid so sync can reject another account's. */
class AccountIdToken(
    val uid: String,
    val value: String,
)
