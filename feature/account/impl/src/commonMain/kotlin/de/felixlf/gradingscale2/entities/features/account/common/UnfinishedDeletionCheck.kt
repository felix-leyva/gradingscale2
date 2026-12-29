package de.felixlf.gradingscale2.entities.features.account.common

import de.felixlf.gradingscale2.entities.usecases.account.GetUnfinishedDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ResumeDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Asked at every opening. No answer at all in time counts as "nothing": the next opening asks again. */
internal class UnfinishedDeletionCheck(
    private val resumeDeletion: ResumeDeletionUseCase,
    private val getUnfinishedDeletion: GetUnfinishedDeletionUseCase,
) {
    /**
     * A server that is silent for [markerPatience] leaves what this device's record says. The limit around the whole answer
     * would lose that too, so the patience has to end first: the difference is for the reads before the server is asked.
     */
    suspend operator fun invoke(markerPatience: Duration = MARKER_PATIENCE): UnfinishedDeletion? {
        // It can wait for a deletion that still runs behind a closed window.
        withTimeoutOrNull(TIMEOUT) { resumeDeletion() }
        return withTimeoutOrNull(TIMEOUT) { getUnfinishedDeletion(markerPatience) }
    }

    private companion object {
        val TIMEOUT = 15.seconds
        val MARKER_PATIENCE = 12.seconds
    }
}
