package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/** All students (§5.1), A–Z; also the input of StudentNameMatcher for the paste preview and quick add. */
fun interface GetStudentsUseCase {
    operator fun invoke(): Flow<ImmutableList<StudentWithClasses>>
}
