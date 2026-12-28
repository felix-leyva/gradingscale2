package de.felixlf.gradingscale2.network.sharing

import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** For the client of an account's deletion: with no way to an anonymous token it cannot act on anonymous shares. */
internal object NoAnonymousSession : AuthTokenProvider {
    private val none = MutableStateFlow<String?>(null)

    override fun getTokenFlow(): StateFlow<String?> = none

    override suspend fun refreshToken(): Result<String> = Result.failure(UnsupportedOperationException("No anonymous session here"))
}
