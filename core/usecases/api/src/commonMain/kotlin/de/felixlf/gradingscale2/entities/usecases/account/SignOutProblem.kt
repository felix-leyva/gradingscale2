package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.AccountError

sealed interface SignOutProblem {
    /** Only for [SignOutData.Remove]. "It stays in your account" would be untrue for these [count] changes. */
    data class UnsentChanges(val count: Int) : SignOutProblem

    data class NotSignedOut(val error: AccountError) : SignOutProblem
}
