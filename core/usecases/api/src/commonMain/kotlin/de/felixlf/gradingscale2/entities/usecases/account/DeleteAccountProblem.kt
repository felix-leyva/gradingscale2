package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.sharing.ShareId
import kotlinx.collections.immutable.ImmutableSet

/** The account may still exist after each of them. */
sealed interface DeleteAccountProblem {
    /** This device has not begun a deletion, so the screen may say that nothing has changed. */
    data class NotStarted(val cause: ConfirmSignInError) : DeleteAccountProblem

    /** This device's record of the deletion cannot be read or written, so nothing was sent now. */
    data object NotStored : DeleteAccountProblem

    /**
     * A deletion has begun and the sign-in must be confirmed to go on. [cause]: why the last try of that failed, null before it.
     * [settledShares] is set once the online part is known to be done: nothing about shared items can be chosen any more.
     */
    data class NeedsProof(val cause: ConfirmSignInError?, val settledShares: SharesChoice? = null) : DeleteAccountProblem

    /** A deletion has begun and can be continued. Never "nothing has changed": a lost answer looks like this too. */
    data class Unfinished(val cause: AccountError) : DeleteAccountProblem

    /**
     * There is a shared item the teacher was not told of, so none was removed in this run; the data and the account are there.
     * [items] are all there are now.
     */
    data class SharesToConfirm(val items: ImmutableSet<ShareId>) : DeleteAccountProblem

    /**
     * The server keeps some shared items for now; the data and the account are there. Go on by trying again, or with
     * [SharesChoice.Keep].
     */
    data object SharesNotStopped : DeleteAccountProblem

    /**
     * The online part is done, and [shares] is the choice it was done with. Another one was asked for, so nothing was sent: it
     * must not look as if it had been followed.
     */
    data class SharesSettled(val shares: SharesChoice) : DeleteAccountProblem

    /**
     * A deletion on this device has finished its online part and what to do with its data here is still open. That comes first:
     * [GetUnfinishedDeletionUseCase] has it. It can be an earlier account, or this one if the call came again after its success.
     */
    data object EarlierDataFirst : DeleteAccountProblem
}
