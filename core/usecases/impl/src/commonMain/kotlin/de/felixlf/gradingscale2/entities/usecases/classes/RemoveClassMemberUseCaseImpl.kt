package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.repositories.StudentRepository

internal class RemoveClassMemberUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
    private val studentRepository: StudentRepository,
) : RemoveClassMemberUseCase {
    override suspend fun invoke(classId: String, studentId: String): Option<RemovedClassMember> = option {
        val student = ensureNotNull(ReadCap.firstOf(studentRepository.getStudentById(studentId)))
        val update = schoolClassRepository.updateClass(classId, emptyList()) { schoolClass ->
            schoolClass.copy(studentIds = schoolClass.studentIds.remove(studentId))
        }.bind()
        ensure(studentId in update.before.studentIds)
        RemovedClassMember(classId = classId, student = student)
    }
}
