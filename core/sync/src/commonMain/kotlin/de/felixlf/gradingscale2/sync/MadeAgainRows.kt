package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Rows that the teacher deleted, sent, and then made again without sending that yet. A restore raises their old tombstone, which
 * is no news: it was known here before the row was made again, so it must not delete it (#117). Also long after the download, if
 * the tombstone had to wait. A row that this device knew as alive is deleted as always.
 */
internal suspend fun SyncTransaction.madeAgainKeys(due: List<DueRow>): Set<RowKey> = due
    .filter { it.row.content is RemoteContent.Tombstone && it.known?.isFromBefore == true && it.known.isDeleted }
    .mapNotNull { it.known?.key }
    .filter { key ->
        val local = LocalVersion.read(this, key, knownRows.find(key))
        local.isStored && local.isUnsent
    }
    .toSet()
