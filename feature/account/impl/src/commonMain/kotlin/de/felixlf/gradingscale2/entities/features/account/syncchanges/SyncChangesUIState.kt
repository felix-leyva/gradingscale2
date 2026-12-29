package de.felixlf.gradingscale2.entities.features.account.syncchanges

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.notice.SyncChange
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableSet

/** Not a data class: the changes hold names of pupils, which must not be printed. */
internal class SyncChangesUIState(
    /** False until the stored list was read, so that "nothing to look at" never flashes. */
    val isLoaded: Boolean = false,
    val changes: ImmutableList<SyncChange> = persistentListOf(),
    /** Nothing waits to be sent and no other change is refused. */
    val isAllElseSynced: Boolean = false,
    /** The refused change whose report no mail app took: its line shows the address instead. */
    val reportNotOpened: RowKey? = null,
) {
    /** All that can be confirmed. "OK to all" marks only those of it which the screen has shown. */
    val idsToConfirm: ImmutableSet<Long> = changes.flatMap { it.idsToConfirm }.toImmutableSet()

    val isEmpty: Boolean = isLoaded && changes.isEmpty()

    val refusedCount: Int = changes.count { it.notice is SyncNotice.NotAccepted }

    /**
     * The set-aside grades with [noticeId]. A grade which is set aside later gives the list of its rubric a new id, so
     * [rubric] finds it again.
     */
    fun setAside(noticeId: Long, rubric: RowKey?): SyncNotice.GradesSetAside? {
        val lists = changes.mapNotNull { it.setAside }
        return lists.firstOrNull { it.id == noticeId } ?: lists.firstOrNull { it.subject == rubric }
    }
}
