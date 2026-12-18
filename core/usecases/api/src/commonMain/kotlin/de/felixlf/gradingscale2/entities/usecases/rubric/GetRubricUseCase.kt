package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.coroutines.flow.Flow

fun interface GetRubricUseCase {
    operator fun invoke(rubricId: String): Flow<Rubric?>
}
