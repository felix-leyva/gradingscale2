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
        val addedIds = added.addedStudentIds.toSet()
        schoolClassRepository.updateClass(added.classId, emptyList()) { schoolClass ->
            schoolClass.copy(studentIds = schoolClass.studentIds.removeAll { it in addedIds })
        }.bind()
        added.createdStudents.forEach { student -> studentRepository.deleteStudent(student.id) }
    }
}
