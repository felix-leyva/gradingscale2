package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap

internal class UpdateGradeScaleUseCaseImpl(private val gradeScaleRepository: GradeScaleRepository) : UpdateGradeScaleUseCase {
    override suspend operator fun invoke(gradeScaleName: String, gradeScaleId: String, defaultGradeName: String): Option<String> =
        option {
            val grades = ensureNotNull(ReadCap.firstOf(gradeScaleRepository.getGradeScaleById(gradeScaleId))?.grades)

            val initialGradeScale = GradeScale(
                gradeScaleName = gradeScaleName,
                id = gradeScaleId,
                totalPoints = 10.0,
                grades = grades,
            )
            gradeScaleRepository.upsertGradeScale(initialGradeScale).bind()
        }
}
