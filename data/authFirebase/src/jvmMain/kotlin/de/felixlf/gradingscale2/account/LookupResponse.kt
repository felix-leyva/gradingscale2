package de.felixlf.gradingscale2.account

import kotlinx.serialization.Serializable

@Serializable
internal class LookupResponse(val users: List<User> = emptyList()) {
    @Serializable
    class User(
        val localId: String? = null,
        val email: String? = null,
        val emailVerified: Boolean = false,
        /** Name and picture are read only to see that they must be removed; they are never stored. */
        val displayName: String? = null,
        val photoUrl: String? = null,
    ) {
        val hasProfile: Boolean = !displayName.isNullOrEmpty() || !photoUrl.isNullOrEmpty()
    }
}
