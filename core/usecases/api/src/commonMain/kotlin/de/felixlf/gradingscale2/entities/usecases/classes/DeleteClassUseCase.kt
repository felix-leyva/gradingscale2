package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass

/**
 * Refused while evaluations use the class (§5.2, §7: "Not possible: 2 evaluations use it. Archive it instead.");
 * students stay stored. Right = the class as it was, for RestoreClassUseCase.
 */
fun interface DeleteClassUseCase {
    suspend operator fun invoke(classId: String): Either<DeleteClassError, SchoolClass>
}
