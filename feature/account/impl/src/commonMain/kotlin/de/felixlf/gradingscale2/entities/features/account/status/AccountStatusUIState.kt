package de.felixlf.gradingscale2.entities.features.account.status

/** What the account button and the expired notice need to know. */
internal sealed interface AccountStatusUIState {
    /** Kept apart from [SignedOut], so a signed-in teacher is not asked to sign in at every start. */
    data object Restoring : AccountStatusUIState

    data object SignedOut : AccountStatusUIState

    data class SignedIn(val initial: String?) : AccountStatusUIState

    /** [initial] is null if the stored account cannot be opened. */
    data class Expired(val initial: String?) : AccountStatusUIState
}
