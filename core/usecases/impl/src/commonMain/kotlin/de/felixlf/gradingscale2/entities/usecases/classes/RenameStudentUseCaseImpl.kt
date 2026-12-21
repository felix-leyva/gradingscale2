package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.StudentRepository

internal class RenameStudentUseCaseImpl(
    private val studentRepository: StudentRepository,
) : RenameStudentUseCase {
    override suspend fun invoke(studentId: String, name: String): Option<Unit> = option {
        val student = ensureNotNull(ReadCap.firstOf(studentRepository.getStudentById(studentId)))
        if (student.name != name) studentRepository.upsertStudents(listOf(student.copy(name = name))).bind()
    }
}
