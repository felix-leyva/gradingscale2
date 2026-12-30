package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.SharesChoice

sealed interface UnfinishedDeletion {
    /**
     * The deletion of the signed-in account has begun, maybe on another device. [removesLocalData] is the choice made before,
     * as is [shares], which is null without a record on this device. [isSharesOpen] is false once the online part is done: then
     * nothing about shared items is asked or done any more. [canCancel] is null if only the server knows whether it has begun
     * and it did not say: then neither cancelling is offered nor that nothing can be undone.
     */
    data class Account(
        val removesLocalData: Boolean,
        val canCancel: Boolean?,
        val shares: SharesChoice?,
        val isSharesOpen: Boolean,
    ) : UnfinishedDeletion

    /**
     * Without a sign-in it cannot go on, and nobody can tell whether the account still exists. Offer to sign in again, and "The
     * account is already deleted" ([ConfirmAccountGoneUseCase]).
     */
    data class SignInLost(val uid: String) : UnfinishedDeletion

    /**
     * The account is gone; what to do with the data on this device is open. [isDeletedElsewhere]: nobody has asked yet, and a
     * sign-in of [uid] that is still here is only a sign-out that has not worked.
     */
    data class LocalData(val uid: String, val isDeletedElsewhere: Boolean = false) : UnfinishedDeletion
}
