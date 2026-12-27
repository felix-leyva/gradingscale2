package de.felixlf.gradingscale2.anonymous

import de.felixlf.gradingscale2.AuthUserGateway

/** A handle on one uid: [idTokens] refuses it once another identity has replaced it. */
internal class RestAnonymousUser(
    override val uid: String,
    private val idTokens: suspend (uid: String, forceRefresh: Boolean) -> String,
) : AuthUserGateway {
    override suspend fun getIdToken(forceRefresh: Boolean): String = idTokens(uid, forceRefresh)
}
