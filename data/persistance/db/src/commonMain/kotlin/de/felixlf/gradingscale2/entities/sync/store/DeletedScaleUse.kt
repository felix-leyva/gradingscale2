package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import de.felixlf.gradingscale2.SyncNoticeQueries
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.persistentListOf

/** What the deletion of the scale of a rubric still means here, asked each time: the teacher or a pull may have changed it. */
internal class DeletedScaleUse(private val queries: SyncNoticeQueries, private val localRows: LocalRows) {
    /**
     * For good: the rubric is gone or names another scale, or the scale is stored, also a damaged one, which is not deleted.
     * A damaged rubric names nothing that could be compared, so only the stored scale ends it.
     */
    suspend fun isOver(rubricKey: RowKey, scaleId: String): Boolean = when (val row = localRows.read(rubricKey)) {
        LocalRow.Gone -> true
        LocalRow.Damaged -> isStored(scaleId)
        is LocalRow.Present -> rubricOf(row)?.gradeScaleId != scaleId || isStored(scaleId)
    }

    /**
     * Whether another scale can be chosen, by the rule of the rubric editor: not for "one per grade" with grades. Null if there
     * is nothing to tell: it is over, the rubric cannot be read or it has no evaluation.
     */
    suspend fun isLocked(rubricKey: RowKey, scaleId: String): Boolean? {
        val rubric = rubricOf(localRows.read(rubricKey)) ?: return null
        if (rubric.gradeScaleId != scaleId || isStored(scaleId) || !hasEvaluation(rubric)) return null
        return rubric.levelMode == LevelMode.OnePerGrade && hasGrades(rubric)
    }

    private fun rubricOf(row: LocalRow): Rubric? = ((row as? LocalRow.Present)?.item as? SyncItem.Rubric)?.rubric

    private suspend fun isStored(scaleId: String): Boolean =
        localRows.read(RowKey(SyncCollectionType.GradeScales, persistentListOf(scaleId))) != LocalRow.Gone

    private suspend fun hasEvaluation(rubric: Rubric): Boolean = queries.hasEvaluationOfRubric(rubric.id).awaitAsOne()

    private suspend fun hasGrades(rubric: Rubric): Boolean =
        queries.selectGradesOfRubric(rubric.id).awaitAsList().isNotEmpty()
}
