package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.sync.transport.TransportError

/** Brings the known revs up to date, because a refused row may only have been behind another device (§4.3). */
internal class PullAfterRefusal(
    private val pullChanges: PullChanges,
    private val store: OwnStore,
) {
    suspend fun pull(): Either<PushResult, Unit> = either {
        pullChanges().mapLeft { problem ->
            // Perhaps the data changed hands too, which is a mismatch and no pause
            if (problem == PullProblem.Server(TransportError.OtherAccount)) store.transaction { }.bind()
            problem.toPushResult()
        }.bind()
    }
}
