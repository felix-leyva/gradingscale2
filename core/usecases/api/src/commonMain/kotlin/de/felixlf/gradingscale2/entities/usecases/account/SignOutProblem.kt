package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.AccountError

sealed interface SignOutProblem {
    /** Only for [SignOutData.Remove]: [loss] is more than the teacher has agreed to. All of it, not only what is new. */
    data class MayLose(val loss: SignOutLoss) : SignOutProblem

    /**
     * Only for [SignOutData.Remove], and nothing the teacher agrees to changes it: what is here may be the only copy. The
     * screen "Your account was deleted" (v2 10) asks about it.
     */
    data object AccountDeleted : SignOutProblem

    /** As [AccountDeleted], but the account is there and only its data is gone or replaced. The teacher can only keep the data. */
    data object NotOnServer : SignOutProblem

    data class NotSignedOut(val error: AccountError) : SignOutProblem
}
