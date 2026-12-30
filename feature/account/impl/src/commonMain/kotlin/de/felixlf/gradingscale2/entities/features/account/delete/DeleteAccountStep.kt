package de.felixlf.gradingscale2.entities.features.account.delete

internal sealed interface DeleteAccountStep {
    data object Loading : DeleteAccountStep

    /** Nothing has begun yet. */
    data object Confirm : DeleteAccountStep

    /**
     * A deletion of the signed-in account has begun, here or on another device. [canCancel] is null if the server did not say
     * whether it has: the screen then claims neither that it can nor that it cannot be undone.
     */
    data class Finish(val canCancel: Boolean?, val asksForProof: Boolean = false) : DeleteAccountStep

    /** Without a sign-in nobody can tell whether the account still exists. */
    data object SignInLost : DeleteAccountStep

    /** The account is gone; keep or remove what is on this device. */
    data object LocalData : DeleteAccountStep

    /** The same question, asked by the app: another device deleted the account. Keeping is chosen until the teacher says else. */
    data object DeletedElsewhere : DeleteAccountStep

    data class LocalDataFailed(val removes: Boolean) : DeleteAccountStep

    /** [isAccountDeletedNow] is false when only the data of an earlier deletion was decided: another account may be signed in. */
    data class Done(val data: LocalDataEnd, val isAccountDeletedNow: Boolean) : DeleteAccountStep

    data object Cancelled : DeleteAccountStep
}
