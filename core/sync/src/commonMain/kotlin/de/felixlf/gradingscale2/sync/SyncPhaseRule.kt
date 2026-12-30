package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncPhase

/**
 * The phase of an account that syncs. [last] is null before the first round. What the last round found stays while the next one
 * runs, or the badge would flicker with every attempt, and with every idle round.
 */
internal fun syncPhaseOf(last: RoundResult?, waitingChanges: Int): SyncPhase = when (last) {
    is RoundResult.Paused -> SyncPhase.Paused(last.reason)
    RoundResult.Unreachable -> SyncPhase.Offline
    RoundResult.Done -> if (waitingChanges > 0) SyncPhase.Syncing else SyncPhase.Synced
    RoundResult.TryLater, RoundResult.FullResyncNeeded, null -> SyncPhase.Syncing
}
