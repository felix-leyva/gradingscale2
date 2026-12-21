package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository

internal class RenameClassUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
) : RenameClassUseCase {
    override suspend fun invoke(classId: String, name: String): Option<Unit> =
        schoolClassRepository.updateClass(classId, emptyList()) { it.copy(name = name) }.map {}
}
