package de.felixlf.gradingscale2.sync

/**
 * What to do with a server row that is new to this device (§7.1). Pure, so that the whole table is tested without a
 * database.
 */
internal object RemoteRowRule {
    /** [isUnsent]: this device has a real change of the row that the server does not know. */
    fun decide(isTombstone: Boolean, isUnsent: Boolean, isStored: Boolean): RemoteRowAction = when {
        !isUnsent -> if (isTombstone) RemoteRowAction.DELETE else RemoteRowAction.WRITE
        isStored -> if (isTombstone) RemoteRowAction.DELETE_AND_DISCARD else RemoteRowAction.KEEP_LOCAL
        else -> if (isTombstone) RemoteRowAction.SETTLE else RemoteRowAction.KEEP_DELETED
    }
}
