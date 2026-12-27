package de.felixlf.gradingscale2.entities.features.account.common

import de.felixlf.gradingscale2.entities.usecases.account.GetUnfinishedDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ResumeDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** Asked at every opening. No answer in time counts as "nothing": the next opening asks again. */
internal class UnfinishedDeletionCheck(
    private val resumeDeletion: ResumeDeletionUseCase,
    private val getUnfinishedDeletion: GetUnfinishedDeletionUseCase,
) {
    suspend operator fun invoke(): UnfinishedDeletion? {
        // It can wait for a deletion that still runs behind a closed window.
        withTimeoutOrNull(TIMEOUT) { resumeDeletion() }
        return withTimeoutOrNull(TIMEOUT) { getUnfinishedDeletion() }
    }

    private companion object {
        val TIMEOUT = 15.seconds
    }
}
