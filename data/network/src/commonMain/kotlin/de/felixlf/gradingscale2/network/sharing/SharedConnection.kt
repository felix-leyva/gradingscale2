package de.felixlf.gradingscale2.network.sharing

import arrow.core.Either
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.sharing.SharingError
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Requests with the right identity. The first request of an operation proves the token: after a 401 it is renewed once,
 * and later refusals are about the request itself.
 */
internal class SharedConnection(
    private val rest: SharedRest,
    private val urls: RtdbSharedUrls,
    private val identities: SharingIdentities,
) {
    /** For what anyone may read, so that it works signed out and with an expired account. */
    suspend fun publicRead(url: String, query: HttpRequestBuilder.() -> Unit = {}): Either<SharingError, JsonElement> = either {
        val identity = identities.anonymous().bind()
        json(proving(identity, url, query).bind().response).bind()
    }

    /** The identity to write with, and the sharing switches, read with its token. */
    suspend fun writer(): Either<SharingError, Writer> = either {
        val proven = proving(identities.writer().bind(), urls.switches).bind()
        val switches = json(proven.response).bind()
        Writer(proven.identity, switches as? JsonObject ?: JsonObject(emptyMap()))
    }

    /** The anonymous identity, proven like a writer's, for what needs no account. */
    suspend fun anonymousWriter(): Either<SharingError, SharingIdentity> = either {
        proven(identities.anonymous().bind()).bind()
    }

    /** The identity of the account [uid], proven, for what no other identity may do: also a renewed token has to be its own. */
    suspend fun account(uid: String): Either<SharingError, SharingIdentity> = either {
        proven(identities.account(uid).bind()) { identities.account(uid, forceRefresh = true) }.bind()
    }

    /** One read with an identity which is proven already. */
    suspend fun read(identity: SharingIdentity, url: String): Either<SharingError, JsonElement> = either {
        json(get(identity, url) ?: raise(SharingError.Unreachable)).bind()
    }

    suspend fun get(identity: SharingIdentity, url: String): SharedResponse? = rest.get(url, identity.token)

    suspend fun patch(identity: SharingIdentity, body: JsonObject): SharedResponse? = rest.patch(urls.root, identity.token, body)

    /** The switches are read because every identity may, and their answer tells that the token is taken. */
    private suspend fun proven(
        identity: SharingIdentity,
        renew: suspend () -> Either<SharingError, SharingIdentity> = { identities.renewed(identity) },
    ): Either<SharingError, SharingIdentity> = either {
        val proven = proving(identity, urls.switches, renew = renew).bind()
        json(proven.response).bind()
        proven.identity
    }

    private suspend fun proving(
        identity: SharingIdentity,
        url: String,
        query: HttpRequestBuilder.() -> Unit = {},
        renew: suspend () -> Either<SharingError, SharingIdentity> = { identities.renewed(identity) },
    ): Either<SharingError, Proven> = either {
        val first = rest.get(url, identity.token, query) ?: raise(SharingError.Unreachable)
        if (first.status != HttpStatusCode.Unauthorized) {
            Proven(identity, first)
        } else {
            val renewed = renew().bind()
            Proven(renewed, rest.get(url, renewed.token, query) ?: raise(SharingError.Unreachable))
        }
    }

    private fun json(response: SharedResponse): Either<SharingError, JsonElement> = either {
        ensure(response.isSuccess) { response.error() }
        response.json() ?: raise(SharingError.Unreadable)
    }

    class Writer(val identity: SharingIdentity, val switches: JsonObject)

    private class Proven(val identity: SharingIdentity, val response: SharedResponse)
}
