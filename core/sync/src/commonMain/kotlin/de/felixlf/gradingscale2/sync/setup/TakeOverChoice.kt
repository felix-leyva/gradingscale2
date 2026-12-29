package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion

/** What a take-over is asked to do, and what the teacher has seen when saying so. */
internal sealed interface TakeOverChoice {
    /** Nobody was asked: only right while one side holds nothing of a teacher. */
    data object Automatic : TakeOverChoice

    data class Combine(val question: SyncSetupQuestion.BothHaveData) : TakeOverChoice

    data class UseAccountData(val question: SyncSetupQuestion.BothHaveData) : TakeOverChoice

    data class ReplaceOtherData(val question: SyncSetupQuestion.DataOfOtherAccount) : TakeOverChoice
}
