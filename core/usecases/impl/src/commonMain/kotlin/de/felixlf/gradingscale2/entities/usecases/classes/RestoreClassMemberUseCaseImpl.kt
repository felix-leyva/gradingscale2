package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.repositories.StudentRepository

internal class RestoreClassMemberUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
    private val studentRepository: StudentRepository,
) : RestoreClassMemberUseCase {
    override suspend fun invoke(removed: RemovedClassMember): Option<Unit> = option {
        val studentId = removed.student.id
        ensureNotNull(ReadCap.firstOf(studentRepository.getStudentById(studentId)))
        schoolClassRepository.updateClass(removed.classId, emptyList()) { schoolClass ->
            if (studentId in schoolClass.studentIds) schoolClass else schoolClass.copy(studentIds = schoolClass.studentIds.add(studentId))
        }.bind()
    }
}
