package de.felixlf.gradingscale2.entities.sync

/** What the UI may say about sync as a whole. Single rows that failed are notices of their own (#119). */
sealed interface SyncPhase {
    /** No account syncs on this device, or this build has no sync. Show nothing. */
    data object Off : SyncPhase

    /** The last round ended well and nothing waits. Rows the server refused can still exist. */
    data object Synced : SyncPhase

    /**
     * Something is on its way, or will be tried again without the teacher. That covers rows which wait for a refused row, so
     * this can last until the refused one is edited.
     */
    data object Syncing : SyncPhase

    /** The server could not be reached. The teacher need not do anything. */
    data object Offline : SyncPhase

    /** Trying again does not help before [reason] is gone. */
    data class Paused(val reason: SyncPause) : SyncPhase
}
