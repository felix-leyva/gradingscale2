package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError

/** The account may still exist after each of them. */
sealed interface DeleteAccountProblem {
    /** This device has not begun a deletion, so the screen may say that nothing has changed. */
    data class NotStarted(val cause: ConfirmSignInError) : DeleteAccountProblem

    /** This device's record of the deletion cannot be read or written, so nothing was sent now. */
    data object NotStored : DeleteAccountProblem

    /** A deletion has begun and the sign-in must be confirmed to go on. [cause]: why the last try of that failed, null before it. */
    data class NeedsProof(val cause: ConfirmSignInError?) : DeleteAccountProblem

    /** A deletion has begun and can be continued. Never "nothing has changed": a lost answer looks like this too. */
    data class Unfinished(val cause: AccountError) : DeleteAccountProblem

    /**
     * A deletion on this device has finished its online part and what to do with its data here is still open. That comes first:
     * [GetUnfinishedDeletionUseCase] has it. It can be an earlier account, or this one if the call came again after its success.
     */
    data object EarlierDataFirst : DeleteAccountProblem
}
