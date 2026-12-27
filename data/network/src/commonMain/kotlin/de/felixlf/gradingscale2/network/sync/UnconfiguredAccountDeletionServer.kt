package de.felixlf.gradingscale2.network.sync

import arrow.core.Either
import arrow.core.left
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.sync.transport.TransportError

/** Of a build without a shared database: it sends nothing, asks for no token and never claims that something is deleted. */
internal object UnconfiguredAccountDeletionServer : AccountDeletionServer {
    override val isConfigured: Boolean = false

    override suspend fun isMarked(uid: String): Either<TransportError, Boolean> = TransportError.Unreachable.left()

    override suspend fun mark(uid: String): Either<TransportError, Unit> = TransportError.Unreachable.left()

    override suspend fun deleteData(uid: String): Either<TransportError, Unit> = TransportError.Unreachable.left()
}
