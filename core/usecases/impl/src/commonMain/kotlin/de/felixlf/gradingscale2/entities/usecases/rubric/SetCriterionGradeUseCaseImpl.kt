package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.None
import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository

internal class SetCriterionGradeUseCaseImpl(
    private val criterionGradeRepository: CriterionGradeRepository,
) : SetCriterionGradeUseCase {
    /**
     * Refuses a damaged grade so that no new invalid value is stored. Undo of a student delete and rubric edits use the
     * repository instead, because they must copy stored values unchanged.
     */
    override suspend operator fun invoke(grade: CriterionGrade): Option<Unit> =
        if (grade.isDamaged) None else criterionGradeRepository.upsertCriterionGrade(grade)
}
