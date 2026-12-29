package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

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
        private val providerUserInfo: List<Provider> = emptyList(),
    ) {
        @Transient
        val signInMethods: List<SignInMethod> = providerUserInfo.mapNotNull { signInMethodOf(it.providerId, it.email) }

        @Transient
        val provider: AccountProvider = accountProviderOf(providerUserInfo.map { it.providerId })

        val hasProfile: Boolean = !displayName.isNullOrEmpty() || !photoUrl.isNullOrEmpty()
    }

    @Serializable
    class Provider(val providerId: String = "", val email: String? = null)
}
