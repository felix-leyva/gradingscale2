package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import arrow.core.Some
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map

/**
 * Reads what is stored, combines it with the editor's copy ([EditedRubricMerge]), reads the grades that the write is about
 * to prune, writes, then restores grade by grade. The reads and the write are separate transactions: a rubric change stored
 * in between is overwritten, and a grade added in between would be pruned without being returned. The editor stays open
 * while the teacher is grading, but hiding it saves at once, so only a grade added within that one write could be lost.
 */
internal class SaveEditedRubricUseCaseImpl(
    private val rubricRepository: RubricRepository,
    private val criterionGradeRepository: CriterionGradeRepository,
    private val upsertRubric: UpsertRubricUseCase,
    private val gradeScaleRepository: GradeScaleRepository,
) : SaveEditedRubricUseCase {
    override suspend operator fun invoke(
        base: Rubric,
        rubric: Rubric,
        restoreGrades: ImmutableList<CriterionGrade>,
    ): Option<EditedRubricSave> = option {
        require(rubric.id.isNotBlank()) { "The editor only saves stored rubrics" }
        // Before the rubric, which must be read right before the write. Without scales only fewer old texts are dropped.
        val scales = ReadCap.firstOf(gradeScaleRepository.gradeScales) ?: persistentListOf()
        // Wrapped, because a stored null means "not stored yet" and must differ from a read that timed out.
        val stored = ensureNotNull(ReadCap.firstOf(rubricRepository.getRubricById(rubric.id).map { Option.fromNullable(it) }))
        val written = stored.fold({ rubric }, { EditedRubricMerge.combine(base = base, edited = rubric, stored = it, scales = scales) })
        // Writing without them would delete grades that Undo could not restore.
        val removed = ensureNotNull(gradesPrunedBy(stored.getOrNull(), written))
        upsertRubric(written).bind()
        EditedRubricSave(removed = removed, notRestored = restore(restoreGrades, written.leafCriterionIds))
    }

    /** null = the grades cannot be read, so the save must not run; empty = nothing will be pruned. */
    private suspend fun gradesPrunedBy(stored: Rubric?, written: Rubric): ImmutableList<CriterionGrade>? {
        val lostLeafIds = stored?.let { it.leafCriterionIds - written.leafCriterionIds }.orEmpty()
        if (lostLeafIds.isEmpty()) return persistentListOf()
        return ReadCap.firstOf(criterionGradeRepository.getGradesForCriteria(lostLeafIds))
    }

    private suspend fun restore(grades: ImmutableList<CriterionGrade>, leafIds: Set<String>): ImmutableList<CriterionGrade> =
        grades
            .filter { it.criterionId in leafIds }
            .filterNot { criterionGradeRepository.upsertCriterionGrade(it) is Some }
            .toImmutableList()
}
