package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.examples.ShippedExamples
import de.felixlf.gradingscale2.entities.examples.UntouchedExample
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.RubricRepository

internal class HasOnlyUntouchedExampleUseCaseImpl(
    private val rubricRepository: RubricRepository,
    private val shippedExamples: ShippedExamples,
) : HasOnlyUntouchedExampleUseCase {
    override suspend operator fun invoke(): Boolean {
        val only = ReadCap.firstOf(rubricRepository.rubrics)?.singleOrNull() ?: return false
        return UntouchedExample(shippedExamples.all()).isUntouched(only)
    }
}
