package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass

/**
 * Takes back a class that was just created (the Undo of "New class"); the teacher cannot delete a class, only archive it
 * (#269). Refused while evaluations use it; its students stay stored. Right = the class as it was.
 */
fun interface DeleteClassUseCase {
    suspend operator fun invoke(classId: String): Either<DeleteClassError, SchoolClass>
}
