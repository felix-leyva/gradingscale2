package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountError

/** [code] stays beside [error] because what a code means depends on the request. */
internal class AuthRestFailure(
    val code: String,
    val error: AccountError,
)
