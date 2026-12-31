package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem

/** Which deleted thing explains a lost change to the teacher. Pure. */
internal object LostSubject {
    /** The first that was deleted counts: whoever deletes an evaluation knows of no pupil who went with it. */
    private val order = listOf(
        SyncCollectionType.Evaluations,
        SyncCollectionType.Rubrics,
        SyncCollectionType.Students,
        SyncCollectionType.Classes,
        SyncCollectionType.GradeScales,
    )

    /**
     * [cause]: the deleted row that takes [lost] along, or [lost] itself.
     *
     * The rubric of a grade is never the reason: it goes only after its evaluations, and one with a tombstone stays while an
     * evaluation is left.
     */
    fun of(lost: SyncItem, deleted: Set<RowKey>, cause: RowKey): RowKey {
        val related = (lost.parents + lost.key).filter { it in deleted }
        return order.firstNotNullOfOrNull { collection -> related.firstOrNull { it.collection == collection } } ?: cause
    }
}
