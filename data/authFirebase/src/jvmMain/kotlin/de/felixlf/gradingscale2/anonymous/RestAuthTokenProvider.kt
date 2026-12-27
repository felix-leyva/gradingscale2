package de.felixlf.gradingscale2.anonymous

import de.felixlf.gradingscale2.AuthGateway
import de.felixlf.gradingscale2.FirebaseAuthTokenProvider
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/** Lazy, because [FirebaseAuthTokenProvider] signs in as soon as it exists and startup must not. */
internal class RestAuthTokenProvider(
    auth: AuthGateway?,
    scope: CoroutineScope,
    log: (String) -> Unit,
) : AuthTokenProvider {
    private val delegate by lazy { FirebaseAuthTokenProvider(scope, { auth }, log) }

    override fun getTokenFlow(): StateFlow<String?> = delegate.getTokenFlow()

    override suspend fun refreshToken(): Result<String> = delegate.refreshToken()
}
