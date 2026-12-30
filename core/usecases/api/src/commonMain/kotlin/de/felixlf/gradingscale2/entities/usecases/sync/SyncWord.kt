package de.felixlf.gradingscale2.entities.usecases.sync

/** What a screen which saves the teacher's work may add about sync. */
sealed interface SyncWord {
    /** No sync here, or it is under way: the screen keeps the words it has without an account. */
    data object Unsaid : SyncWord

    data object Synced : SyncWord

    data class OnlyHere(val waitingChanges: Int) : SyncWord
}
