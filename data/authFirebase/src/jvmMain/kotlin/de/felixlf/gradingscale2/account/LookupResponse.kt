package de.felixlf.gradingscale2.account

import kotlinx.serialization.Serializable

@Serializable
internal class LookupResponse(val users: List<User> = emptyList()) {
    @Serializable
    class User(
        val localId: String? = null,
        val email: String? = null,
        val emailVerified: Boolean = false,
    )
}
