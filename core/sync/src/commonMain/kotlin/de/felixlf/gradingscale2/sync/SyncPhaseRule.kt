package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncPhase

/**
 * The phase of an account that syncs. [last] is null before the first round. A pause and a lost connection stay visible while
 * a retry runs, or the badge would flicker with every attempt.
 */
internal fun syncPhaseOf(last: RoundResult?, isRunning: Boolean, waitingChanges: Int): SyncPhase = when (last) {
    is RoundResult.Paused -> SyncPhase.Paused(last.reason)
    RoundResult.Unreachable -> SyncPhase.Offline
    RoundResult.Done -> if (isRunning || waitingChanges > 0) SyncPhase.Syncing else SyncPhase.Synced
    RoundResult.TryLater, RoundResult.FullResyncNeeded, null -> SyncPhase.Syncing
}
