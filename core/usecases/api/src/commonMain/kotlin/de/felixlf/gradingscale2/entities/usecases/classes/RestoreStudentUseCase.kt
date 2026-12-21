package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent

/** Undo of DeleteStudentUseCase: one atomic write (StudentDao.restoreStudent); None when the id exists again. */
fun interface RestoreStudentUseCase {
    suspend operator fun invoke(deleted: DeletedStudent): Option<Unit>
}
