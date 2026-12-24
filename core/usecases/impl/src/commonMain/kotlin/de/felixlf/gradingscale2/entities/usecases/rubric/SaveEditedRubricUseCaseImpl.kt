package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.first

/**
 * Reads the grades that the write is about to prune, writes, then restores grade by grade. The reads and the write are
 * separate transactions: a grade added in between would be pruned without being returned. The editor stays open
 * while the teacher is grading, but hiding it saves at once, so only a grade added within that one write could be lost.
 */
internal class SaveEditedRubricUseCaseImpl(
    private val rubricRepository: RubricRepository,
    private val criterionGradeRepository: CriterionGradeRepository,
    private val upsertRubric: UpsertRubricUseCase,
) : SaveEditedRubricUseCase {
    override suspend operator fun invoke(
        rubric: Rubric,
        restoreGrades: ImmutableList<CriterionGrade>,
    ): Option<EditedRubricSave> {
        require(rubric.id.isNotBlank()) { "The editor only saves stored rubrics" }
        val removed = gradesPrunedBy(rubric)
        return upsertRubric(rubric).map {
            EditedRubricSave(removed = removed, notRestored = restore(restoreGrades, rubric.leafCriterionIds))
        }
    }

    private suspend fun gradesPrunedBy(rubric: Rubric): ImmutableList<CriterionGrade> {
        val persisted = rubricRepository.getRubricById(rubric.id).first() ?: return persistentListOf()
        val lostLeafIds = persisted.leafCriterionIds - rubric.leafCriterionIds
        if (lostLeafIds.isEmpty()) return persistentListOf()
        return criterionGradeRepository.getGradesForCriteria(lostLeafIds).first()
    }

    private suspend fun restore(grades: ImmutableList<CriterionGrade>, leafIds: Set<String>): ImmutableList<CriterionGrade> =
        grades
            .filter { it.criterionId in leafIds }
            .filterNot { criterionGradeRepository.upsertCriterionGrade(it) is Some }
            .toImmutableList()
}
