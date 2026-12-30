package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import kotlinx.collections.immutable.persistentListOf

internal class CombineWithStoredRubricUseCaseImpl(
    private val rubricRepository: RubricRepository,
    private val gradeScaleRepository: GradeScaleRepository,
) : CombineWithStoredRubricUseCase {
    override suspend operator fun invoke(base: Rubric, edited: Rubric, beforeTyping: Rubric): Option<CombinedRubric> = option {
        // As for a save: without scales only fewer old texts are dropped.
        val scales = ReadCap.firstOf(gradeScaleRepository.gradeScales) ?: persistentListOf()
        // Not stored and not readable are the same here: there is nothing to take over.
        val stored = ensureNotNull(ReadCap.firstOf(rubricRepository.getRubricById(edited.id)))
        EditedRubricMerge.combineAndReport(base = base, edited = edited, stored = stored, scales = scales, beforeTyping = beforeTyping)
    }
}
