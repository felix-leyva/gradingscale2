package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import arrow.core.Some
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map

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
    ): Option<EditedRubricSave> = option {
        require(rubric.id.isNotBlank()) { "The editor only saves stored rubrics" }
        // Writing without them would delete grades that Undo could not restore.
        val removed = ensureNotNull(gradesPrunedBy(rubric))
        upsertRubric(rubric).bind()
        EditedRubricSave(removed = removed, notRestored = restore(restoreGrades, rubric.leafCriterionIds))
    }

    /** null = the stored state cannot be read, so the save must not run; empty = nothing will be pruned. */
    private suspend fun gradesPrunedBy(rubric: Rubric): ImmutableList<CriterionGrade>? {
        // Wrapped, because a stored null means "not stored yet" and must differ from a read that timed out.
        val stored = ReadCap.firstOf(rubricRepository.getRubricById(rubric.id).map { Option.fromNullable(it) }) ?: return null
        val lostLeafIds = stored.getOrNull()?.let { it.leafCriterionIds - rubric.leafCriterionIds }.orEmpty()
        if (lostLeafIds.isEmpty()) return persistentListOf()
        return ReadCap.firstOf(criterionGradeRepository.getGradesForCriteria(lostLeafIds))
    }

    private suspend fun restore(grades: ImmutableList<CriterionGrade>, leafIds: Set<String>): ImmutableList<CriterionGrade> =
        grades
            .filter { it.criterionId in leafIds }
            .filterNot { criterionGradeRepository.upsertCriterionGrade(it) is Some }
            .toImmutableList()
}
