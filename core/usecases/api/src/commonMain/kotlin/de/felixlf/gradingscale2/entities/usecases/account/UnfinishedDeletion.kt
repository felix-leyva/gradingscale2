package de.felixlf.gradingscale2.entities.usecases.account

sealed interface UnfinishedDeletion {
    /** The deletion of the signed-in account has begun, maybe on another device. [removesLocalData] is the choice made before. */
    data class Account(val removesLocalData: Boolean, val canCancel: Boolean) : UnfinishedDeletion

    /**
     * Without a sign-in it cannot go on, and nobody can tell whether the account still exists. Offer to sign in again, and "The
     * account is already deleted" ([ConfirmAccountGoneUseCase]).
     */
    data class SignInLost(val uid: String) : UnfinishedDeletion

    /** The account is gone; what to do with the data on this device is open. */
    data class LocalData(val uid: String) : UnfinishedDeletion
}
