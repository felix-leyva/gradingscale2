package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/**
 * Reconciles the `criterion` rows (and the grades/descriptors hanging off them) with a rubric's tree.
 *
 * Rows are updated in place rather than replaced so that grades of surviving leaf criteria keep their
 * foreign keys; only criteria that disappeared or stopped being leaves lose their grades.
 * Must run inside the caller's transaction.
 */
internal class RubricCriteriaSync(
    private val rubricQueries: RubricQueries,
) {
    suspend fun syncCriteria(rubric: Rubric) {
        upsertCriteriaRows(rubric)
        pruneRemovedCriteriaAndGrades(rubric)
    }

    private suspend fun upsertCriteriaRows(rubric: Rubric) {
        // Mains first: sub-criteria rows reference their parent row.
        rubric.criteria.forEachIndexed { mainIndex, main ->
            upsertCriterionRow(criterion = main, rubricId = rubric.id, parentId = null, position = mainIndex.toLong())
        }
        rubric.criteria.forEach { main ->
            main.subCriteria.forEachIndexed { subIndex, sub ->
                upsertCriterionRow(criterion = sub, rubricId = rubric.id, parentId = main.id, position = subIndex.toLong())
            }
        }
    }

    private suspend fun upsertCriterionRow(
        criterion: Criterion,
        rubricId: String,
        parentId: String?,
        position: Long,
    ) {
        val updatedRows = rubricQueries.updateCriterion(
            parent_id = parentId,
            name = criterion.name,
            weight = criterion.weight.toLong(),
            position = position,
            id = criterion.id,
            rubric_id = rubricId,
        )
        if (updatedRows == 0L) {
            rubricQueries.insertCriterion(
                id = criterion.id,
                rubric_id = rubricId,
                parent_id = parentId,
                name = criterion.name,
                weight = criterion.weight.toLong(),
                position = position,
            )
        }
    }

    private suspend fun pruneRemovedCriteriaAndGrades(rubric: Rubric) {
        rubricQueries.deleteDescriptorsByRubricId(rubric.id)
        pruneGradesOfNonLeafCriteria(rubric)
        pruneRemovedCriteria(rubric)
    }

    private suspend fun pruneGradesOfNonLeafCriteria(rubric: Rubric) {
        if (rubric.leafCriterionIds.isEmpty()) {
            rubricQueries.deleteGradesForAllCriteriaByRubricId(rubric.id)
        } else {
            rubricQueries.deleteGradesForCriteriaByRubricIdExcludingIds(
                rubric_id = rubric.id,
                id = rubric.leafCriterionIds,
            )
        }
    }

    private suspend fun pruneRemovedCriteria(rubric: Rubric) {
        if (rubric.allCriterionIds.isEmpty()) {
            rubricQueries.deleteSubCriteriaByRubricId(rubric.id)
            rubricQueries.deleteCriteriaByRubricId(rubric.id)
        } else {
            rubricQueries.deleteSubCriteriaByRubricIdExcludingIds(
                rubric_id = rubric.id,
                id = rubric.allCriterionIds,
            )
            rubricQueries.deleteCriteriaByRubricIdExcludingIds(
                rubric_id = rubric.id,
                id = rubric.allCriterionIds,
            )
        }
    }
}
