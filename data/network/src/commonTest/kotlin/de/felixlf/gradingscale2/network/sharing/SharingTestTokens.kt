package de.felixlf.gradingscale2.network.sharing

import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.sync.fake.unsignedIdToken
import kotlinx.coroutines.flow.MutableStateFlow

/** The anonymous session: a token for [uid], or none until [refreshToken] creates it. Another [provider] is not anonymous. */
class SharingTestTokens(
    private val uid: String,
    hasToken: Boolean = true,
    private val canCreate: Boolean = true,
    private val provider: String = "anonymous",
) : AuthTokenProvider {
    private val token = MutableStateFlow(if (hasToken) newToken() else null)
    var refreshes = 0
        private set

    override fun getTokenFlow() = token

    override suspend fun refreshToken(): Result<String> {
        refreshes++
        if (!canCreate) return Result.failure(IllegalStateException("No session"))
        return Result.success(newToken().also { token.value = it })
    }

    private fun newToken() = unsignedIdToken(uid, provider, emailVerified = null)
}
