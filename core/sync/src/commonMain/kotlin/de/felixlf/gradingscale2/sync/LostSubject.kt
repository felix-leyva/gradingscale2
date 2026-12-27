package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem

/** Which deleted thing explains a lost change to the teacher. Pure. */
internal object LostSubject {
    /** The first that was deleted counts: whoever deletes a rubric knows of no evaluation or pupil that went with it. */
    private val order = listOf(
        SyncCollectionType.Rubrics,
        SyncCollectionType.Evaluations,
        SyncCollectionType.Students,
        SyncCollectionType.Classes,
        SyncCollectionType.GradeScales,
    )

    /** [cause]: the deleted row that takes [lost] along, or [lost] itself. [rubricOfEvaluation] is for a grade, which does not name it. */
    fun of(lost: SyncItem, rubricOfEvaluation: RowKey?, deleted: Set<RowKey>, cause: RowKey): RowKey {
        val related = (lost.parents + lost.key + listOfNotNull(rubricOfEvaluation)).filter { it in deleted }
        return order.firstNotNullOfOrNull { collection -> related.firstOrNull { it.collection == collection } } ?: cause
    }
}
