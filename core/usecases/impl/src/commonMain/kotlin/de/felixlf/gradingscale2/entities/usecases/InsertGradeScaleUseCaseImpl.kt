package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import kotlinx.collections.immutable.persistentListOf
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal class InsertGradeScaleUseCaseImpl(private val gradeScaleRepository: GradeScaleRepository) : InsertGradeScaleUseCase {
    @OptIn(ExperimentalUuidApi::class)
    override suspend operator fun invoke(gradeScaleName: String, defaultGradeName: String): Option<String> =
        option {
            // Random, not "highest + 1": rubrics keep the id of a deleted scale, so an id must never be used twice.
            val gradeScaleId = Uuid.random().toString()

            val initialGrade = Grade(
                namedGrade = defaultGradeName,
                percentage = 0.5,
                idOfGradeScale = gradeScaleId,
                nameOfScale = gradeScaleName,
                uuid = Uuid.random().toString(),
            )
            val initialGradeScale = GradeScale(
                gradeScaleName = gradeScaleName,
                id = gradeScaleId,
                totalPoints = 10.0,
                grades = persistentListOf(initialGrade),
            )
            gradeScaleRepository.upsertGradeScale(initialGradeScale).bind()
        }
}
