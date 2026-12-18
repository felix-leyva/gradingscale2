package de.felixlf.gradingscale2.daosimpl

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.rubric.RubricStructureValidator
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.store.RubricStoreData
import kotlinx.collections.immutable.toPersistentList

/**
 * Pure rubric-aggregate transforms for the KStore backend, emulating the SQL backend's primary keys and
 * `ON DELETE CASCADE` rules so both backends keep the same evaluations and grades after each write.
 */
internal object RubricStoreMutations {
    /**
     * `None` for structurally invalid rubrics or when a criterion ID already belongs to another rubric
     * (the SQL backend rejects the latter through the `criterion` primary key).
     */
    fun upsertRubric(
        current: RubricStoreData,
        rubric: Rubric,
    ): Option<RubricStoreData> = option {
        ensure(RubricStructureValidator.isValid(rubric))
        ensure(ownsOnlyFreeCriterionIds(current, rubric))
        val normalized = rubric.copy(
            descriptors = DescriptorStoreMutations.canonicalize(
                rubricId = rubric.id,
                descriptors = rubric.descriptors,
                validLeafIds = rubric.leafCriterionIds,
            ),
        )
        replaceRubricAndPruneGrades(current, normalized)
    }

    /** `None` when no rubric has [rubricId], matching the SQL backend's "0 rows deleted" result. */
    fun deleteRubric(
        current: RubricStoreData,
        rubricId: String,
    ): Option<RubricStoreData> {
        val target = current.rubrics.firstOrNull { it.id == rubricId } ?: return None
        return Some(removeRubricWithEvaluationsAndGrades(current, target))
    }

    private fun ownsOnlyFreeCriterionIds(
        current: RubricStoreData,
        rubric: Rubric,
    ): Boolean {
        val otherRubricsCriterionIds = current.rubrics
            .filter { it.id != rubric.id }
            .flatMap { it.allCriterionIds }
            .toSet()
        return rubric.allCriterionIds.none { it in otherRubricsCriterionIds }
    }

    /** Grades survive only on criteria that are still leaves; removed or newly-parented criteria lose them. */
    private fun replaceRubricAndPruneGrades(
        current: RubricStoreData,
        normalized: Rubric,
    ): RubricStoreData {
        val previous = current.rubrics.firstOrNull { it.id == normalized.id }
        val staleCriterionIds = previous?.let { it.allCriterionIds - normalized.leafCriterionIds }.orEmpty()

        val updatedRubrics = if (previous != null) {
            current.rubrics.map { existing -> if (existing.id == normalized.id) normalized else existing }
        } else {
            current.rubrics + normalized
        }.toPersistentList()

        val updatedGrades = if (staleCriterionIds.isEmpty()) {
            current.criterionGrades
        } else {
            current.criterionGrades.filterNot { it.criterionId in staleCriterionIds }.toPersistentList()
        }

        return current.copy(rubrics = updatedRubrics, criterionGrades = updatedGrades)
    }

    private fun removeRubricWithEvaluationsAndGrades(
        current: RubricStoreData,
        target: Rubric,
    ): RubricStoreData {
        val removedEvaluationIds = current.evaluations
            .filter { it.rubricId == target.id }
            .map { it.id }
            .toSet()
        return current.copy(
            rubrics = current.rubrics.filterNot { it.id == target.id }.toPersistentList(),
            evaluations = current.evaluations.filterNot { it.rubricId == target.id }.toPersistentList(),
            criterionGrades = current.criterionGrades
                .filterNot { it.evaluationId in removedEvaluationIds || it.criterionId in target.allCriterionIds }
                .toPersistentList(),
        )
    }
}
