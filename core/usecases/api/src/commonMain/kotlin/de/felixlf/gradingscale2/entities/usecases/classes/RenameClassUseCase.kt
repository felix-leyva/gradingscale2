package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option

/**
 * Inline "Class name" field that saves on every change: stored as typed (OQ-10), because trimming an auto-saving field
 * fights the cursor. No write when unchanged (Some); None for an unknown class, a timed-out read or a failed write.
 */
fun interface RenameClassUseCase {
    suspend operator fun invoke(classId: String, name: String): Option<Unit>
}
