package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Either
import arrow.core.Option
import arrow.core.getOrElse
import arrow.core.raise.Raise
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.raise.ensureNotNull
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.repositories.StudentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The class is read first because updateClass answers None for an unknown class and for a failed write alike. */
internal class RemoveClassMemberUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
    private val studentRepository: StudentRepository,
) : RemoveClassMemberUseCase {
    override suspend fun invoke(classId: String, studentId: String): Either<RemoveClassMemberError, RemovedClassMember> = either {
        val storedClass = stored(schoolClassRepository.getClassById(classId))
        ensure(studentId in storedClass.studentIds) { RemoveClassMemberError.NotMember }
        val student = stored(studentRepository.getStudentById(studentId))
        val update = schoolClassRepository.updateClass(classId, emptyList()) { schoolClass ->
            schoolClass.copy(studentIds = schoolClass.studentIds.remove(studentId))
        }.getOrElse { raise(RemoveClassMemberError.Failed) }
        // Removed meanwhile, for example by a double tap.
        ensure(studentId in update.before.studentIds) { RemoveClassMemberError.NotMember }
        RemovedClassMember(classId = classId, student = student)
    }

    /** A read that timed out is a failure; a row that is not stored leaves nothing to remove. */
    private suspend fun <T : Any> Raise<RemoveClassMemberError>.stored(source: Flow<T?>): T {
        val read = ensureNotNull(ReadCap.firstOf(source.map { Option.fromNullable(it) })) { RemoveClassMemberError.Failed }
        return ensureNotNull(read.getOrNull()) { RemoveClassMemberError.NotMember }
    }
}
