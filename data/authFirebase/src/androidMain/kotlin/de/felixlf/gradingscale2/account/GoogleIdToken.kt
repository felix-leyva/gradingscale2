package de.felixlf.gradingscale2.account

/** What Firebase needs for a sign-in with Google. Not a data class, whose text would quote both. */
internal class GoogleIdToken(val idToken: String, val rawNonce: String)
