package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.examples.ExampleRubricId
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.RubricRepository

internal class ImportExampleRubricUseCaseImpl(
    private val gradeScaleRepository: GradeScaleRepository,
    private val rubricRepository: RubricRepository,
    private val idGenerator: RubricIdGenerator,
) : ImportExampleRubricUseCase {
    override suspend fun invoke(example: ExampleRubric, gradeScaleId: String): Either<ImportExampleError, String> = either {
        val storedScaleIds = gradeScaleRepository.getStoredGradeScaleIds().getOrElse { raise(ImportExampleError.NotSaved) }
        ensure(gradeScaleId in storedScaleIds) { ImportExampleError.ScaleMissing }

        example.toRubric(ExampleRubricId.of(idGenerator()), gradeScaleId)
            .flatMap { rubric -> rubricRepository.upsertRubric(rubric) }
            .getOrElse { raise(ImportExampleError.NotSaved) }
    }
}
