package de.felixlf.gradingscale2.account

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The token endpoint answers in snake case. Not a data class: it holds tokens. */
@Serializable
internal class TokenResponse(
    @SerialName("id_token") val idToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in") val expiresIn: String,
)
