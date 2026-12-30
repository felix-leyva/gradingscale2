package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Either
import de.felixlf.gradingscale2.entities.examples.ExampleRubric

/** Copies an example into the rubrics, a new one every time, and returns its id. */
fun interface ImportExampleRubricUseCase {
    /** [gradeScaleId] is the one the preview named; if it is gone by now nothing is written, so the teacher is never surprised. */
    suspend operator fun invoke(example: ExampleRubric, gradeScaleId: String): Either<ImportExampleError, String>
}
