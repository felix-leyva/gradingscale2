package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncPause

sealed interface PushResult {
    /** What is still pending has to wait for something else, such as a parent the server refused. */
    data object Done : PushResult

    /**
     * The server is unreachable or has not acknowledged the batch yet, or the database refused a write. Also when it refuses
     * several rows and nothing tells whether they are bad: that costs refused batches in each call, so wait longer (#115).
     */
    data object TryLater : PushResult

    /** The server's epoch is not the local one, or this device never downloaded it (#111, #117). Never for a deleted account. */
    data object FullResyncNeeded : PushResult

    /** The database is of another account or device (§9, §13.2) and was left alone. #116 decides what happens to it. */
    data object StateMismatch : PushResult

    /** Trying again does not help before [reason] is gone. */
    data class Paused(val reason: SyncPause) : PushResult
}
