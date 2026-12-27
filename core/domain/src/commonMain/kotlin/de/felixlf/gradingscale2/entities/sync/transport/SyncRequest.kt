package de.felixlf.gradingscale2.entities.sync.transport

import arrow.core.Either
import arrow.core.flatMap
import de.felixlf.gradingscale2.entities.network.AccountService

/**
 * [request] with a token of [uid]. The server does not say whether it refused the token or the request, so a refused one is
 * sent once more with a fresh token.
 */
suspend fun <T> AccountService.syncRequest(
    uid: String,
    request: suspend (idToken: String) -> Either<TransportError, T>,
): Either<TransportError, T> {
    val first = syncToken(uid).flatMap { request(it.value) }
    return if (first.leftOrNull() == TransportError.Refused) {
        syncToken(uid, forceRefresh = true).flatMap { request(it.value) }
    } else {
        first
    }
}
