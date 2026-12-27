package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository

/**
 * Reads nothing first: a class that comes back (a second Undo, or sync) between a check here and the write would be
 * overwritten by the old snapshot, so the DAO checks and writes in one transaction.
 */
internal class RestoreClassUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
) : RestoreClassUseCase {
    override suspend fun invoke(deleted: SchoolClass): Option<Unit> = schoolClassRepository.restoreClass(deleted)
}
