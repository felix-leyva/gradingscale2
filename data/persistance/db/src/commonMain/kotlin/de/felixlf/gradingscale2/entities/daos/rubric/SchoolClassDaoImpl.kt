package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import arrow.core.None
import arrow.core.Option
import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.entities.daos.SchoolClassDao
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class SchoolClassDaoImpl(
    private val classesQueries: ClassesQueries,
    private val dispatcherProvider: DispatcherProvider,
    private val mapper: SchoolClassDbMapper,
    private val syncExecutor: SchoolClassSyncExecutor,
) : SchoolClassDao {
    override fun getAllClasses(): Flow<ImmutableList<SchoolClass>> =
        classesQueries.selectAllClassesWithMembers(::ClassMemberRow)
            .asFlow()
            .mapToList(dispatcherProvider.io)
            .map(mapper::fromClassRows)
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    override fun getClassById(id: String): Flow<SchoolClass?> =
        classesQueries.selectClassByIdWithMembers(id, ::ClassMemberRow)
            .asFlow()
            .mapToList(dispatcherProvider.io)
            .map(mapper::fromClassByIdRows)
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    override suspend fun upsertClass(schoolClass: SchoolClass, newStudents: Collection<Student>): Option<Unit> {
        if (!SchoolClassStructureValidator.isValid(schoolClass, newStudents)) return None
        return write { Unit.takeIf { syncExecutor.upsertClass(schoolClass, newStudents) } }
    }

    override suspend fun restoreClass(schoolClass: SchoolClass): Option<Unit> {
        if (!SchoolClassStructureValidator.isValid(schoolClass)) return None
        return write { Unit.takeIf { syncExecutor.restoreClass(schoolClass) } }
    }

    override suspend fun addMembers(
        classId: String,
        studentIds: Collection<String>,
        newStudents: Collection<Student>,
    ): Option<ImmutableList<String>> {
        if (!SchoolClassStructureValidator.isValidAddition(studentIds, newStudents)) return None
        return write { syncExecutor.addMembers(classId, studentIds, newStudents) }
    }

    override suspend fun removeMembers(classId: String, studentIds: Collection<String>): Option<ImmutableList<String>> =
        write { syncExecutor.removeMembers(classId, studentIds) }

    override suspend fun renameClass(classId: String, name: String): Option<Unit> =
        write { syncExecutor.updateDetails(classId) { it.copy(name = name) } }

    override suspend fun setClassArchived(classId: String, archived: Boolean): Option<Unit> =
        write { syncExecutor.updateDetails(classId) { it.copy(archived = if (archived) 1L else 0L) } }

    /** One transaction; a null result of [block] rolls everything back. */
    private suspend fun <T : Any> write(block: suspend () -> T?): Option<T> = withContext(dispatcherProvider.io) {
        Option.catch {
            classesQueries.transactionWithResult {
                block() ?: rollback(null)
            }
        }.flatMap { Option.fromNullable(it) }
    }

    /** Memberships are deleted explicitly first so their observers re-emit (the cascade is only a safety net). */
    override suspend fun deleteClass(classId: String): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                classesQueries.transactionWithResult {
                    if (classesQueries.countEvaluationsForClass(classId).awaitAsOne() > 0L) rollback(0L)
                    classesQueries.deleteClassStudentsByClassId(classId)
                    classesQueries.deleteClassById(classId)
                }
            }.filter { deletedRows -> deletedRows > 0L }.map {}
        }
}
