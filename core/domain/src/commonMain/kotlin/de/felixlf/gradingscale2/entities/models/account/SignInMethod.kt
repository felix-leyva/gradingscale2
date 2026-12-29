package de.felixlf.gradingscale2.entities.models.account

/** One way to sign in to the account. [email] is the address of that way, which can differ from the account's for Google. */
data class SignInMethod(val provider: AccountProvider, val email: String?)
