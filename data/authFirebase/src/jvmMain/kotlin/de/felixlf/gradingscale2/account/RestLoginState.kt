package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.network.LoginState

/**
 * Asks the server about the login on desktop. Not over the token renewal of the service, which would end the session. Every
 * call must have its turn in the queue of the service.
 */
internal class RestLoginState(
    private val api: AuthRestApi,
    private val state: AccountState,
    private val cached: (uid: String, idToken: String, expiresIn: String) -> AccountState.CachedToken,
) {
    suspend fun stateOf(uid: String): LoginState {
        val before = state.snapshot
        val refreshToken = before.account?.takeIf { it.uid == uid }?.refreshToken
        return when {
            refreshToken != null -> ask(before, uid, refreshToken)
            before.account?.uid == uid && state.isKnownGone(uid) -> LoginState.Gone
            else -> LoginState.Unclear
        }
    }

    private suspend fun ask(before: AccountState.Snapshot, uid: String, refreshToken: String): LoginState {
        val answer = before.idToken?.let { api.lookup(it.idToken.value) }
        val isStale = answer == null || answer.leftOrNull()?.code in STALE_ID_TOKEN_CODES
        return if (isStale) renewAndAsk(before, uid, refreshToken) else answer.fold(::afterFailure) { loginOf(it, uid) }
    }

    /** The server may have replaced the refresh token, so the new one is kept. */
    private suspend fun renewAndAsk(before: AccountState.Snapshot, uid: String, refreshToken: String): LoginState =
        api.refresh(refreshToken).fold(::afterFailure) { renewed ->
            state.renew(before, renewed.refreshToken, cached(uid, renewed.idToken, renewed.expiresIn))
            api.lookup(renewed.idToken).fold(::afterFailure) { loginOf(it, uid) }
        }

    private fun loginOf(user: LookupResponse.User, uid: String): LoginState =
        if (user.localId == uid) LoginState.Exists else LoginState.Unclear

    private fun afterFailure(failure: AuthRestFailure): LoginState =
        if (failure.code == AuthRestErrors.NO_USER) LoginState.Gone else LoginState.Unclear

    private companion object {
        val STALE_ID_TOKEN_CODES = setOf("INVALID_ID_TOKEN", "TOKEN_EXPIRED")
    }
}
