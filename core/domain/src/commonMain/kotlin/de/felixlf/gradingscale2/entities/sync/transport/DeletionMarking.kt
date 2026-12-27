package de.felixlf.gradingscale2.entities.sync.transport

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.raise.either
import arrow.core.raise.ensure

/** How every [AccountDeletionServer] writes the marker. */
object DeletionMarking {
    /**
     * The marker can be written only once, so a failed [write] may mean that it is there already: [isMarked] decides. That
     * read also renews a token which was the reason of the refusal, hence the one other write.
     */
    suspend fun mark(
        write: suspend () -> Either<TransportError, Unit>,
        isMarked: suspend () -> Either<TransportError, Boolean>,
    ): Either<TransportError, Unit> = either {
        val error = write().leftOrNull() ?: return@either
        if (isMarked().getOrElse { false }) return@either
        ensure(error == TransportError.Refused) { error }
        write().bind()
    }
}
