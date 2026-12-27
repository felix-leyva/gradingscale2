package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType

/** A row whose entry a deletion ends, as it was before the deletion. [cause]: the row with the tombstone, which can be this one. */
internal class UnsentRow(
    val key: RowKey,
    val version: LocalVersion,
    val cause: RowKey,
) {
    /** Roster rows are bookkeeping of the app: the teacher never made a change to one. */
    val isLostWork: Boolean = version.isLostByDelete && key.collection != SyncCollectionType.RosterRows
}
