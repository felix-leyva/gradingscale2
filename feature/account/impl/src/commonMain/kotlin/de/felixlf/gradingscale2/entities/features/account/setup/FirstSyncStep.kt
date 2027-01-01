package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.setup.FirstSyncPart
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import kotlinx.collections.immutable.ImmutableList
import kotlin.time.Duration

/** What the window shows. */
internal sealed interface FirstSyncStep {
    data object Hidden : FirstSyncStep

    /** A question to the teacher; [isAskedAgain] after an answer to an older one, which changed nothing. */
    sealed interface Question : FirstSyncStep {
        val isAskedAgain: Boolean
    }

    data class BothHaveData(
        val question: SyncSetupQuestion.BothHaveData,
        val usesAccountOnly: Boolean,
        override val isAskedAgain: Boolean,
        /** Since the last change in the account, null if nobody knows it. */
        val changedAgo: Duration?,
    ) : Question

    data class OtherAccount(
        val question: SyncSetupQuestion.DataOfOtherAccount,
        val replaces: Boolean,
        override val isAskedAgain: Boolean,
    ) : Question

    /** Accepted before the first synchronisation (#476). Not accepting leaves the teacher signed in, without sync. */
    data class StudentDataTerms(
        val question: SyncSetupQuestion.AcceptTerms,
        override val isAskedAgain: Boolean,
    ) : Question

    data class Progress(val direction: SetupDirection, val parts: ImmutableList<FirstSyncPart>) : FirstSyncStep

    /** An answer could not be carried out. */
    data class NothingChanged(val obstacle: SetupObstacle) : FirstSyncStep
}
