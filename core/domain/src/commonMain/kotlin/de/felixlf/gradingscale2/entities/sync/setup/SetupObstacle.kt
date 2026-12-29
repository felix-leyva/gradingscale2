package de.felixlf.gradingscale2.entities.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncPause

/** Why the first sign-in cannot go on. Nothing was written. */
sealed interface SetupObstacle {
    data object Offline : SetupObstacle

    /** Tried again by itself. */
    data object TryLater : SetupObstacle

    /** Trying again does not help before [reason] is gone. */
    data class Paused(val reason: SyncPause) : SetupObstacle
}
