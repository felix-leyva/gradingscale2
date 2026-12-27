package de.felixlf.gradingscale2.network.sync

import arrow.core.Either
import arrow.core.flatMap
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.sync.transport.DeletionMarking
import de.felixlf.gradingscale2.entities.sync.transport.ServerAnswers
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.entities.sync.transport.syncRequest
import de.felixlf.gradingscale2.entities.sync.transport.syncToken
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.parameter
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

/** `AccountDeletionServer` over the Realtime Database REST interface. */
internal class RtdbAccountDeletionServer(
    private val client: HttpClient,
    private val databaseUrl: String,
    private val accounts: AccountService,
) : AccountDeletionServer {
    override val isConfigured: Boolean = true

    override suspend fun isMarked(uid: String): Either<TransportError, Boolean> = accounts.syncRequest(uid) { idToken ->
        client.readJson(urls(uid).accountState, idToken, RequestLimits.Small).flatMap(ServerAnswers::isAccountDeleting)
    }

    override suspend fun mark(uid: String): Either<TransportError, Unit> =
        DeletionMarking.mark(write = { writeMarker(uid) }, isMarked = { isMarked(uid) })

    override suspend fun deleteData(uid: String): Either<TransportError, Unit> = accounts.syncRequest(uid) { idToken ->
        written {
            client.delete(urls(uid).user) {
                authorize(idToken, RequestLimits.Rows)
                parameter("print", "silent")
                // The limit a server has otherwise can refuse a large tree, and the rules allow no deleting in pieces.
                parameter("writeSizeLimit", "unlimited")
            }
        }
    }

    private suspend fun writeMarker(uid: String): Either<TransportError, Unit> =
        accounts.syncToken(uid).flatMap { token ->
            written {
                client.put(urls(uid).deletionMarker) {
                    authorize(token.value, RequestLimits.Small)
                    contentType(ContentType.Application.Json)
                    setBody(SERVER_TIME)
                }
            }
        }

    private fun urls(uid: String) = RtdbSyncUrls(databaseUrl, uid)

    private companion object {
        const val SERVER_TIME = """{".sv":"timestamp"}"""
    }
}
