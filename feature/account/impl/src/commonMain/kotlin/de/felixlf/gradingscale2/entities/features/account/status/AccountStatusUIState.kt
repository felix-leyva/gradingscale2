package de.felixlf.gradingscale2.entities.features.account.status

/** What the account button and the expired notice need to know. */
internal sealed interface AccountStatusUIState {
    /** Kept apart from [SignedOut], so a signed-in teacher is not asked to sign in at every start. */
    data object Restoring : AccountStatusUIState

    data object SignedOut : AccountStatusUIState

    data class SignedIn(
        val initial: String?,
        val mark: SyncMark = SyncMark.None,
        /** For the notice which asks to update. */
        val waitingChanges: Int = 0,
    ) : AccountStatusUIState

    /** [initial] is null if the stored account cannot be opened. */
    data class Expired(val initial: String?, val waitingChanges: Int = 0) : AccountStatusUIState

    /** Comes before the others, because it also explains them. [initial] is null when nobody is signed in. */
    data class DeletionOpen(val initial: String?, val notice: DeletionNotice) : AccountStatusUIState
}
