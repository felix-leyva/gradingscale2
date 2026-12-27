package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** One consistent read of the whole list. */
internal data class StoredNotices(
    val notices: ImmutableList<StoredNotice>,
    val refused: ImmutableList<RefusedChange>,
) {
    fun toSyncNotices(): ImmutableList<SyncNotice> =
        (notices.map { it.toSyncNotice() } + refused.map { it.toSyncNotice() }).toImmutableList()
}
