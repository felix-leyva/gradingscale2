package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Rows that the teacher deleted, sent, and then made again without sending that yet. A restore raises their old tombstone, which
 * is no news: it was known here before the row was made again, so it must not delete it (#117). Also long after the download, if
 * the tombstone had to wait. The same for an old copy that finds the tombstone which it had sent itself before the row was made
 * again. A row that this device knew as alive is deleted as always.
 */
internal suspend fun SyncTransaction.madeAgainKeys(due: List<DueRow>): Set<RowKey> =
    due.filter { isMadeAgain(it) }.mapNotNull { it.row.key }.toSet()

private suspend fun SyncTransaction.isMadeAgain(due: DueRow): Boolean {
    val tombstone = due.row.content as? RemoteContent.Tombstone ?: return false
    val local = LocalVersion.read(this, tombstone.key, due.known)
    if (!local.isStored) return false
    val isKnownFromBefore = due.known?.isFromBefore == true && due.known.isDeleted
    return (isKnownFromBefore && local.isUnsent) || changes.oldCopy(tombstone.key)?.isVersionSent(tombstone.rev, hash = null) == true
}
