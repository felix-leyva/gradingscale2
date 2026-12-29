package de.felixlf.gradingscale2.entities.sync.notice

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

/**
 * One line of "What sync changed". A merge and the grades it set aside are one line: [notice] is the merge and [setAside] its
 * grades; for grades alone both are the same notice. The badge of the account has to count these lines, not the notices.
 * Not a data class: a notice holds names of pupils.
 */
class SyncChange(val notice: SyncNotice, val setAside: SyncNotice.GradesSetAside?) {
    /** What "OK" marks. Empty for a refused change, which cannot be confirmed, and for set-aside grades already seen. */
    val idsToConfirm: ImmutableSet<Long> = listOfNotNull(notice.idToConfirm, setAside?.idToConfirm).toImmutableSet()

    /** Counts for "things to look at": false once only seen set-aside grades are left, which stay until they are deleted. */
    val isToLookAt: Boolean = notice is SyncNotice.NotAccepted || idsToConfirm.isNotEmpty()

    override fun toString(): String = "SyncChange($notice)"
}

private val SyncNotice.idToConfirm: Long?
    get() = when (this) {
        is SyncNotice.DeletedElsewhere -> id
        is SyncNotice.GradesSetAside -> id.takeUnless { isSeen }
        is SyncNotice.ClassIsBack -> id
        is SyncNotice.RubricCombined -> id
        is SyncNotice.NotAccepted -> null
    }

/** In the order of the notices; a joined line stands where the first of its two notices stands. */
fun ImmutableList<SyncNotice>.toSyncChanges(): ImmutableList<SyncChange> {
    val merges = filterIsInstance<SyncNotice.RubricCombined>().associateBy { it.subject }
    val setAside = filterIsInstance<SyncNotice.GradesSetAside>().associateBy { it.subject }
    return map { notice ->
        when (notice) {
            is SyncNotice.RubricCombined -> SyncChange(notice, setAside[notice.subject])
            is SyncNotice.GradesSetAside -> SyncChange(merges[notice.subject] ?: notice, notice)
            else -> SyncChange(notice, setAside = null)
        }
    }.distinctBy { it.notice }.toImmutableList()
}
