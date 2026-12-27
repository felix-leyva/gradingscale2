package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.ReadCap

internal class UpdateGradeScaleUseCaseImpl(private val gradeScaleRepository: GradeScaleRepository) : UpdateGradeScaleUseCase {
    override suspend operator fun invoke(gradeScaleName: String, gradeScaleId: String, defaultGradeName: String): Option<String> =
        option {
            val stored = ensureNotNull(ReadCap.firstOf(gradeScaleRepository.getGradeScaleById(gradeScaleId)))

            val initialGradeScale = GradeScale(
                gradeScaleName = gradeScaleName,
                id = gradeScaleId,
                totalPoints = stored.totalPoints,
                grades = stored.grades,
            )
            gradeScaleRepository.upsertGradeScale(initialGradeScale).bind()
        }
}
