package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import arrow.core.None
import arrow.core.Option
import arrow.core.toOption
import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.entities.daos.StudentDao
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.sync.store.SyncTraces
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import de.felixlf.gradingscale2.Student as DbStudent

internal class StudentDaoImpl(
    private val classesQueries: ClassesQueries,
    private val dispatcherProvider: DispatcherProvider,
    private val snapshotSql: StudentSnapshotSql,
    private val restoreSql: StudentRestoreSql,
    private val syncTraces: SyncTraces,
) : StudentDao {
    override fun getAllStudents(): Flow<ImmutableList<Student>> =
        classesQueries.selectAllStudents()
            .asFlow()
            .mapToList(dispatcherProvider.io)
            .map { rows -> rows.map(::toStudent).toImmutableList() }
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    override fun getStudentById(id: String): Flow<Student?> =
        classesQueries.selectStudentById(id)
            .asFlow()
            .mapToOneOrNull(dispatcherProvider.io)
            .map { row -> row?.let(::toStudent) }
            .flowOn(dispatcherProvider.io)
            .distinctUntilChanged()

    override suspend fun upsertStudents(students: Collection<Student>): Option<Unit> {
        if (!SchoolClassStructureValidator.hasUniqueNonBlankIds(students.map { it.id })) return None
        return withContext(dispatcherProvider.io) {
            Option.catch {
                classesQueries.transaction {
                    students.forEach { student -> upsertStudentRow(student) }
                }
            }
        }
    }

    /**
     * Grades → roster rows → memberships → student, child first: SQLDelight notifies only the tables a statement
     * names (plus direct cascades), so relying on the two-hop cascade would leave grade observers stale. The snapshot
     * is read in the same transaction, so it is exactly what was deleted.
     */
    override suspend fun deleteStudent(studentId: String): Option<DeletedStudent> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                classesQueries.transactionWithResult<DeletedStudent?> {
                    val student = classesQueries.selectStudentById(studentId).awaitAsOneOrNull()?.let(::toStudent) ?: rollback(null)
                    val snapshot = snapshotSql.read(student)
                    classesQueries.deleteGradesForStudentEverywhere(studentId)
                    classesQueries.deleteRosterRowsForStudent(studentId)
                    classesQueries.deleteClassStudentsByStudentId(studentId)
                    classesQueries.deleteStudentById(studentId)
                    syncTraces.removeOfStudent(studentId)
                    snapshot
                }
            }.flatMap { snapshot -> snapshot.toOption() }
        }

    override suspend fun restoreStudent(deleted: DeletedStudent): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                classesQueries.transactionWithResult {
                    if (!restoreSql.restore(deleted)) rollback(false)
                    true
                }
            }.filter { restored -> restored }.map {}
        }

    /** Update first: INSERT OR REPLACE would delete the row and cascade into memberships, rosters and grades. */
    private suspend fun upsertStudentRow(student: Student) {
        val updatedRows = classesQueries.updateStudent(name = student.name, id = student.id)
        if (updatedRows == 0L) classesQueries.insertStudent(id = student.id, name = student.name)
    }

    private fun toStudent(row: DbStudent): Student = Student(id = row.id, name = row.name)
}
