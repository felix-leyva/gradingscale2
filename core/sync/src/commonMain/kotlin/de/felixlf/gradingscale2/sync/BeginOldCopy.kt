package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * The data is an old copy, so it gets a new device and downloads everything (#117). Its unsent changes are not sent before that has
 * ended: [OldCopyEntries] decides about them row by row. What the server was known to have stays, or nobody could tell whether it
 * still has what a change was based on.
 */
internal suspend fun SyncTransaction.beginOldCopy(deviceId: String, installationId: String) {
    changes.setAsOldCopy()
    state.beginOldCopy(deviceId, installationId)
}
