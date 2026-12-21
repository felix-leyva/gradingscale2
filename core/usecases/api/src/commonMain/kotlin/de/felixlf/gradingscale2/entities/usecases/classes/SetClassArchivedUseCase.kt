package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option

/** Archive / Restore (§5.2): evaluations and grades are untouched. Undo = the same call with !archived. */
fun interface SetClassArchivedUseCase {
    suspend operator fun invoke(classId: String, archived: Boolean): Option<Unit>
}
