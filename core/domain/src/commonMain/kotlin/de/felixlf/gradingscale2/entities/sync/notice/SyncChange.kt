package de.felixlf.gradingscale2.entities.sync.notice

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

/**
 * One line of "What sync changed". A merge is one line with the grades it set aside and those it left without a level:
 * [notice] is the merge, [setAside] and [levelsGone] are the others. Without a merge each of the two is a line of its own, where
 * [notice] is the same object. A [SyncNotice.ScaleGone] joins no line, also not the merge of its rubric: what it says to do
 * would get lost in another text. Nor does a [SyncNotice.RubricIsBack]. The badge of the account has to count these lines, not the notices.
 * Not a data class: a notice holds names of pupils.
 */
class SyncChange(
    val notice: SyncNotice,
    val setAside: SyncNotice.GradesSetAside? = null,
    val levelsGone: SyncNotice.LevelsGone? = null,
) {
    /** What "OK" marks. Empty for a refused change, which cannot be confirmed, and for set-aside grades already seen. */
    val idsToConfirm: ImmutableSet<Long> =
        listOfNotNull(notice.idToConfirm, setAside?.idToConfirm, levelsGone?.idToConfirm).toImmutableSet()

    /** Counts for "things to look at": false once only seen set-aside grades are left, which stay until they are deleted. */
    val isToLookAt: Boolean = notice is SyncNotice.NotAccepted || idsToConfirm.isNotEmpty()

    override fun toString(): String = "SyncChange($notice)"
}

private val SyncNotice.idToConfirm: Long?
    get() = when (this) {
        is SyncNotice.DeletedElsewhere -> id
        is SyncNotice.GradesSetAside -> id.takeUnless { isSeen }
        is SyncNotice.ClassIsBack -> id
        is SyncNotice.RubricIsBack -> id
        is SyncNotice.RubricCombined -> id
        is SyncNotice.LevelsGone -> id
        is SyncNotice.ScaleGone -> id
        is SyncNotice.NotAccepted -> null
    }

/** In the order of the notices; a joined line stands where the first of its notices stands. */
fun ImmutableList<SyncNotice>.toSyncChanges(): ImmutableList<SyncChange> {
    val merges = filterIsInstance<SyncNotice.RubricCombined>().associateBy { it.subject }
    val setAside = filterIsInstance<SyncNotice.GradesSetAside>().associateBy { it.subject }
    val levelsGone = filterIsInstance<SyncNotice.LevelsGone>().associateBy { it.subject }

    fun joinedLine(merge: SyncNotice.RubricCombined) = SyncChange(merge, setAside[merge.subject], levelsGone[merge.subject])

    return map { notice ->
        when (notice) {
            is SyncNotice.RubricCombined -> joinedLine(notice)
            is SyncNotice.GradesSetAside -> merges[notice.subject]?.let(::joinedLine) ?: SyncChange(notice, setAside = notice)
            is SyncNotice.LevelsGone -> merges[notice.subject]?.let(::joinedLine) ?: SyncChange(notice, levelsGone = notice)
            else -> SyncChange(notice)
        }
    }.distinctBy { it.notice }.toImmutableList()
}
