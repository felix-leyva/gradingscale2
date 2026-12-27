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

    override suspend fun restoreClass(schoolClass: SchoolClass): Option<Unit> =
        writeLock.withLock { schoolClassDao.restoreClass(schoolClass) }

    override suspend fun addMembers(
        classId: String,
        studentIds: Collection<String>,
        newStudents: Collection<Student>,
    ): Option<ImmutableList<String>> = writeLock.withLock { schoolClassDao.addMembers(classId, studentIds, newStudents) }

    override suspend fun removeMembers(classId: String, studentIds: Collection<String>): Option<ImmutableList<String>> =
        writeLock.withLock { schoolClassDao.removeMembers(classId, studentIds) }

    override suspend fun renameClass(classId: String, name: String): Option<Unit> =
        writeLock.withLock { schoolClassDao.renameClass(classId, name) }

    override suspend fun setClassArchived(classId: String, archived: Boolean): Option<Unit> =
        writeLock.withLock { schoolClassDao.setClassArchived(classId, archived) }

    override suspend fun deleteClass(classId: String): Option<SchoolClass> = writeLock.withLock {
        option {
            val stored = ensureNotNull(ReadCap.firstOf(getClassById(classId)))
            schoolClassDao.deleteClass(classId).bind()
            stored
        }
    }
}
