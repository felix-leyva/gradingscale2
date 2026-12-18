package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Option

fun interface DeleteRubricUseCase {
    suspend operator fun invoke(rubricId: String): Option<Unit>
}
