package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository

internal class ClearCriterionGradeUseCaseImpl(
    private val criterionGradeRepository: CriterionGradeRepository,
) : ClearCriterionGradeUseCase {
    override suspend operator fun invoke(
        evaluationId: String,
        studentId: String,
        criterionId: String,
    ): Option<Unit> =
        criterionGradeRepository.deleteCriterionGrade(
            evaluationId = evaluationId,
            studentId = studentId,
            criterionId = criterionId,
        )
}
