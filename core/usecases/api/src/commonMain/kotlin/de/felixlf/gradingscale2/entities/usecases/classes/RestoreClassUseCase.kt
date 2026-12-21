package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass

/**
 * Undo of delete: same id, name, archived flag and member order; members deleted in the meantime are left out.
 * None without writing when a class with that id exists again (e.g. a second Undo), so the current class is kept.
 */
fun interface RestoreClassUseCase {
    suspend operator fun invoke(deleted: SchoolClass): Option<Unit>
}
