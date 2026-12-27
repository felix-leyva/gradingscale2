package de.felixlf.gradingscale2.entities.sync.transport

import arrow.core.Either

/**
 * The two online steps of deleting an account (architecture §13.3 in gradingscale2design). Not part of [SyncTransport]: it
 * needs no device, and it also serves accounts that may not sync.
 */
interface AccountDeletionServer {
    /** False without a database address or with the release switch off. Then deletion is not offered at all. */
    val isConfigured: Boolean

    suspend fun isMarked(uid: String): Either<TransportError, Boolean>

    /**
     * From here on no device can write, and nobody can take it back. Right if the marker is there, whoever wrote it. Left
     * can mean that it was written after all, or still will be.
     */
    suspend fun mark(uid: String): Either<TransportError, Unit>

    /** Right also when there was nothing. Without the marker the rules refuse it. */
    suspend fun deleteData(uid: String): Either<TransportError, Unit>
}
