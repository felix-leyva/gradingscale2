package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository

internal class SetClassArchivedUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
) : SetClassArchivedUseCase {
    override suspend fun invoke(classId: String, archived: Boolean): Option<Unit> =
        schoolClassRepository.updateClass(classId, emptyList()) { it.copy(archived = archived) }.map {}
}
