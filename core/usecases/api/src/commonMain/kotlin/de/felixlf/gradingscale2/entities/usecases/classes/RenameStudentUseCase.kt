package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option

/** Renames everywhere (§5.1); stored as typed (OQ-10); no write when unchanged. None when unknown or the read times out. */
fun interface RenameStudentUseCase {
    suspend operator fun invoke(studentId: String, name: String): Option<Unit>
}
