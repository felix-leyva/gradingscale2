package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion

/** What a take-over is asked to do, and what the teacher has seen when saying so. */
internal sealed interface TakeOverChoice {
    /** The data of another account that the teacher agreed to lose, null if that was not asked. */
    val replaced: SyncSetupQuestion.DataOfOtherAccount?

    /** Nobody was asked: only right while one side holds nothing of a teacher. */
    data object Automatic : TakeOverChoice {
        override val replaced = null
    }

    data class Combine(val question: SyncSetupQuestion.BothHaveData) : TakeOverChoice {
        override val replaced = null
    }

    data class UseAccountData(val question: SyncSetupQuestion.BothHaveData) : TakeOverChoice {
        override val replaced = null
    }

    data class ReplaceOtherData(val question: SyncSetupQuestion.DataOfOtherAccount) : TakeOverChoice {
        override val replaced = question
    }

    /** Stores the acceptance, then goes on with what had to wait for it. */
    data class AcceptTerms(val question: SyncSetupQuestion.AcceptTerms) : TakeOverChoice {
        override val replaced = question.after
    }
}
