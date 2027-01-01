package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRows

internal val SyncItem.CriterionGrade.evaluationKey: RowKey
    get() = parents.first { it.collection == SyncCollectionType.Evaluations }

/** The rubric that says which criteria can be graded. Null if the evaluation of [grade] is not stored here. */
internal suspend fun LocalRows.rubricKeyOf(grade: SyncItem.CriterionGrade): RowKey? {
    val evaluation = (read(grade.evaluationKey) as? LocalRow.Present)?.item
    return evaluation?.parents?.first { it.collection == SyncCollectionType.Rubrics }
}

/** Null if the row is no readable rubric. */
internal val LocalRow.leafCriterionIds: Set<String>?
    get() = ((this as? LocalRow.Present)?.item as? SyncItem.Rubric)?.rubric?.leafCriterionIds

/**
 * With one of these goes the grade. Not the roster row: a pupil who only left the class is still there, and so is the
 * evaluation.
 */
internal val SyncItem.CriterionGrade.owners: List<RowKey>
    get() = parents.filter { it.collection == SyncCollectionType.Evaluations || it.collection == SyncCollectionType.Students }
