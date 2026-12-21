package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent

/**
 * Deletes the student everywhere, grades included (§5.1). A fresh, capped read counts evaluations with at least one
 * grade of the student; if that is more than [confirmedGradedEvaluations], nothing is deleted and
 * Left(NeedsConfirmation(count)) asks the UI to confirm (§7), so grades are never deleted unconfirmed (OQ-7). Call with
 * 0 first; with the confirmed count after the dialog. Right = what was removed, for RestoreStudentUseCase. Check and
 * delete are separate reads: a grade entered in between is deleted, but comes back with Undo.
 */
fun interface DeleteStudentUseCase {
    suspend operator fun invoke(studentId: String, confirmedGradedEvaluations: Int): Either<DeleteStudentError, DeletedStudent>
}
