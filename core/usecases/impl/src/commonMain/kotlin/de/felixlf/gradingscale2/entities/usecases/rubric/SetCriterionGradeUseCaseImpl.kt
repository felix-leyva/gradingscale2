package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository

internal class SetCriterionGradeUseCaseImpl(
    private val criterionGradeRepository: CriterionGradeRepository,
) : SetCriterionGradeUseCase {
    override suspend operator fun invoke(grade: CriterionGrade): Option<Unit> =
        criterionGradeRepository.upsertCriterionGrade(grade)
}
