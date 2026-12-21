package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.SchoolClassDao
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The lock lives here because this single is the SSOT allowed to hold state; use cases stay stateless. Mutex is not
 * re-entrant, so the locked methods call the DAO directly and never each other.
 */
internal class SchoolClassRepositoryImpl(
    private val schoolClassDao: SchoolClassDao,
) : SchoolClassRepository {
    private val writeLock = Mutex()

    override fun getAllClasses(): Flow<ImmutableList<SchoolClass>> =
        schoolClassDao.getAllClasses()
            .retryTransientErrors("all classes")
            .distinctUntilChanged()

    override fun getClassById(id: String): Flow<SchoolClass?> =
        schoolClassDao.getClassById(id)
            .retryTransientErrors("class $id")
            .distinctUntilChanged()

    override suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Option<Unit> =
        writeLock.withLock { schoolClassDao.upsertClass(schoolClass, newStudents) }

    override suspend fun updateClass(
        classId: String,
        newStudents: Collection<Student>,
        transform: (SchoolClass) -> SchoolClass,
    ): Option<ClassUpdate> = writeLock.withLock {
        option {
            val before = ensureNotNull(ReadCap.firstOf(getClassById(classId)))
            val after = transform(before)
            if (after != before) schoolClassDao.upsertClass(after, newStudents).bind()
            ClassUpdate(before = before, after = after)
        }
    }

    override suspend fun deleteClass(classId: String): Option<SchoolClass> = writeLock.withLock {
        option {
            val stored = ensureNotNull(ReadCap.firstOf(getClassById(classId)))
            schoolClassDao.deleteClass(classId).bind()
            stored
        }
    }
}
