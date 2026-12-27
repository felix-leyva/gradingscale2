package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.repositories.StudentRepository

internal class UndoAddClassMembersUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
    private val studentRepository: StudentRepository,
) : UndoAddClassMembersUseCase {
    override suspend fun invoke(added: AddedClassMembers): Option<Unit> = option {
        schoolClassRepository.removeMembers(added.classId, added.addedStudentIds).bind()
        added.createdStudents.forEach { student -> studentRepository.deleteStudent(student.id) }
    }
}
