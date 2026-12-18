package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade

fun interface SetCriterionGradeUseCase {
    suspend operator fun invoke(grade: CriterionGrade): Option<Unit>
}
