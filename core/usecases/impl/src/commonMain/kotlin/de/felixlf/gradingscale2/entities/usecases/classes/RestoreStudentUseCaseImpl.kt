package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.repositories.StudentRepository

internal class RestoreStudentUseCaseImpl(
    private val studentRepository: StudentRepository,
) : RestoreStudentUseCase {
    override suspend fun invoke(deleted: DeletedStudent): Option<Unit> = studentRepository.restoreStudent(deleted)
}
