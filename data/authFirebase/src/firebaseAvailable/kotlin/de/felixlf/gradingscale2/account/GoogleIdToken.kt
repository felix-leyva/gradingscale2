package de.felixlf.gradingscale2.account

/** Not a data class: the token must not show up in toString(). [email] is null if Google did not tell it. */
internal class GoogleIdToken(val value: String, val email: String?)
