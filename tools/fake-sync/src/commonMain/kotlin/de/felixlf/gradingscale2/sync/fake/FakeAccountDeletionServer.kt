package de.felixlf.gradingscale2.sync.fake

import arrow.core.Either
import arrow.core.flatMap
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.sync.transport.DeletionMarking
import de.felixlf.gradingscale2.entities.sync.transport.ServerAnswers
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.entities.sync.transport.syncRequest
import de.felixlf.gradingscale2.entities.sync.transport.syncToken

/** [AccountDeletionServer] against a [FakeSyncServer], with the token checks and outcomes of the real one. */
class FakeAccountDeletionServer(
    private val server: FakeSyncServer,
    private val accounts: AccountService,
    val network: FakeNetwork,
    override val isConfigured: Boolean = true,
) : AccountDeletionServer {
    override suspend fun isMarked(uid: String): Either<TransportError, Boolean> = accounts.syncRequest(uid) { idToken ->
        val answer = network.exchange { server.accountState(uid, idToken) }
        outcome(answer?.status).flatMap { ServerAnswers.isAccountDeleting(checkNotNull(answer).body) }
    }

    override suspend fun mark(uid: String): Either<TransportError, Unit> =
        DeletionMarking.mark(write = { writeMarker(uid) }, isMarked = { isMarked(uid) })

    override suspend fun deleteData(uid: String): Either<TransportError, Unit> = accounts.syncRequest(uid) { idToken ->
        outcome(network.exchange { server.deleteUser(uid, idToken) })
    }

    private suspend fun writeMarker(uid: String): Either<TransportError, Unit> =
        accounts.syncToken(uid).flatMap { token -> outcome(network.exchange { server.markForDeletion(uid, token.value) }) }

    private fun outcome(status: Int?): Either<TransportError, Unit> = when (status) {
        null -> TransportError.Unreachable.left()
        200 -> Unit.right()
        else -> TransportError.Refused.left()
    }
}
