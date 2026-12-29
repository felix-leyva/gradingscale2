package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.async.coroutines.awaitAsList
import de.felixlf.gradingscale2.SyncNoticeQueries
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList

/**
 * Asks [RubricCalculator], so the list never says more or less than grading shows. While the rubric cannot be read or its
 * scale is not stored, grading cannot be opened either, and nobody can tell which levels there are.
 */
internal class GradesWithoutLevel(private val queries: SyncNoticeQueries, private val localRows: LocalRows) {
    /** Grades of the rubric on a leaf criterion and on one of [levelKeys] that have no value. 0 if nobody can tell. */
    suspend fun count(rubricKey: RowKey, levelKeys: Set<String>): Int {
        val rubric = readableRubric(rubricKey) ?: return 0
        val levels = levelsOf(rubric) ?: return 0
        return queries.selectGradesOfRubric(rubric.id, ::CriterionGrade).awaitAsList().count { grade ->
            grade.criterionId in rubric.leafCriterionIds &&
                grade.levelKey in levelKeys &&
                !grade.isDamaged &&
                RubricCalculator.leafValue(grade, levels) == null
        }
    }

    /** The keys of the levels the rubric has now. Null if nobody can tell. */
    suspend fun levelKeysOf(rubricKey: RowKey): Set<String>? {
        val rubric = readableRubric(rubricKey) ?: return null
        return levelsOf(rubric)?.map { it.key }?.toSet()
    }

    private suspend fun readableRubric(rubricKey: RowKey): Rubric? =
        ((localRows.read(rubricKey) as? LocalRow.Present)?.item as? SyncItem.Rubric)?.rubric

    private suspend fun levelsOf(rubric: Rubric): ImmutableList<RubricLevel>? =
        localRows.gradeScale(rubric.gradeScaleId).getOrNull()?.let { Levels.forRubric(rubric, it) }
}
