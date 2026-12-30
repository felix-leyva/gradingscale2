package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Nothing that was downloaded counts any more, and the next pull begins at the first row (#117). What an unsent change is based on
 * stays: a dropped row would make an unsent deletion no change at all.
 */
internal suspend fun SyncTransaction.downloadFromStart() {
    knownRows.forgetRevisions()
    parkedRows.removeAll()
    state.setCursor(0)
}
