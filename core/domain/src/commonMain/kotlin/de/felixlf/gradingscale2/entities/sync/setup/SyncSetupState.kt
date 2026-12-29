package de.felixlf.gradingscale2.entities.sync.setup

sealed interface SyncSetupState {
    /** Nobody is signed in, a deletion is unfinished, or this build has no sync. */
    data object Off : SyncSetupState

    data object WaitsForEmail : SyncSetupState

    data object Looking : SyncSetupState

    data class NotNow(val reason: SetupObstacle) : SyncSetupState

    data class Asks(val question: SyncSetupQuestion) : SyncSetupState

    /** The data has its owner, and the first complete sync has not ended. */
    data class SettingUp(val progress: FirstSyncProgress) : SyncSetupState

    data object Done : SyncSetupState
}
