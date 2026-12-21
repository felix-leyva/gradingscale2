package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.repositories.StudentRepository
import kotlinx.coroutines.flow.map

/**
 * Refuses when the id exists again (a second Undo), so the current class is never overwritten by the old snapshot.
 * Members deleted since are left out: the DAO refuses unknown students, which would fail the whole restore.
 */
internal class RestoreClassUseCaseImpl(
    private val schoolClassRepository: SchoolClassRepository,
    private val studentRepository: StudentRepository,
) : RestoreClassUseCase {
    override suspend fun invoke(deleted: SchoolClass): Option<Unit> = option {
        val existing = ensureNotNull(ReadCap.firstOf(schoolClassRepository.getClassById(deleted.id).map { Option.fromNullable(it) }))
        ensure(existing.isNone())
        val storedIds = ensureNotNull(ReadCap.firstOf(studentRepository.getAllStudents())).map { it.id }.toSet()
        val restored = deleted.copy(studentIds = deleted.studentIds.removeAll { it !in storedIds })
        schoolClassRepository.upsertClass(restored, emptyList()).bind()
    }
}
