package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncPause

/** Why a [SyncRound] ended, in the words that decide when the next one starts. */
sealed interface RoundResult {
    /** Everything that can be sent is sent. Rows may still wait for another row, and failed ones can exist. */
    data object Done : RoundResult

    /** Apart from [TryLater], because only this may be shown as "offline". */
    data object Unreachable : RoundResult

    /** The server can be reached, but something else went wrong, such as rows it refuses. */
    data object TryLater : RoundResult

    /** #117 answers it. Until then the account is left alone. */
    data object FullResyncNeeded : RoundResult

    /** Trying again does not help before [reason] is gone. */
    data class Paused(val reason: SyncPause) : RoundResult
}
