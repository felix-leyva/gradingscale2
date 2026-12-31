package de.felixlf.gradingscale2.entities.features.account.status

/** What the mark on the gear, the row in the settings and the notice need to know. */
internal sealed interface AccountStatusUIState {
    /** Kept apart from [SignedOut], so a signed-in teacher is not asked to sign in at every start. */
    data object Restoring : AccountStatusUIState

    data object SignedOut : AccountStatusUIState

    data class SignedIn(
        val mark: SyncMark = SyncMark.None,
        /** For the notice which asks to update. */
        val waitingChanges: Int = 0,
    ) : AccountStatusUIState

    data class Expired(val waitingChanges: Int = 0) : AccountStatusUIState

    /** Comes before the others, because it also explains them. */
    data class DeletionOpen(val notice: DeletionNotice) : AccountStatusUIState
}
