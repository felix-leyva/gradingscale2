package de.felixlf.gradingscale2.account

import kotlinx.serialization.Serializable

/** Answer of an account update. New tokens come only when the change needs them. Not a data class: it holds tokens. */
@Serializable
internal class UpdateResponse(
    val idToken: String? = null,
    val refreshToken: String? = null,
    val expiresIn: String? = null,
)
