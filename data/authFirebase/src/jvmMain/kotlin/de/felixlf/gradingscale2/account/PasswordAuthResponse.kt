package de.felixlf.gradingscale2.account

import kotlinx.serialization.Serializable

/** Answer of sign-up and password sign-in. Not a data class: it holds tokens. */
@Serializable
internal class PasswordAuthResponse(
    val localId: String,
    val idToken: String,
    val refreshToken: String,
    val expiresIn: String,
)
