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

    /**
     * The server's epoch is not the local one, or a complete download has not ended (#117). [SyncRound.run] begins one if the
     * account was restored. Never for a deleted account.
     */
    data object FullResyncNeeded : PushResult

    /** The database is of another account or device (§9, §13.2) and was left alone. #116 decides what happens to it. */
    data object StateMismatch : PushResult

    /** Trying again does not help before [reason] is gone. */
    data class Paused(val reason: SyncPause) : PushResult
}
