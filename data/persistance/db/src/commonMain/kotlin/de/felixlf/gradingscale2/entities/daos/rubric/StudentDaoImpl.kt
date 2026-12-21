package de.felixlf.gradingscale2.entities.daos.rubric

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import arrow.core.None
import arrow.core.Option
import de.felixlf.gradingscale2.ClassesQueries
import de.felixlf.gradingscale2.entities.daos.StudentDao
import de.felixlf.gradingscale2.entities.models.rubric.Student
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
     * names (plus direct cascades), so relying on the two-hop cascade would leave grade observers stale.
     */
    override suspend fun deleteStudent(studentId: String): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                classesQueries.transactionWithResult {
                    if (classesQueries.selectStudentById(studentId).awaitAsOneOrNull() == null) rollback(0L)
                    classesQueries.deleteGradesForStudentEverywhere(studentId)
                    classesQueries.deleteRosterRowsForStudent(studentId)
                    classesQueries.deleteClassStudentsByStudentId(studentId)
                    classesQueries.deleteStudentById(studentId)
                }
            }.filter { deletedRows -> deletedRows > 0L }.map {}
        }

    /** Update first: INSERT OR REPLACE would delete the row and cascade into memberships, rosters and grades. */
    private suspend fun upsertStudentRow(student: Student) {
        val updatedRows = classesQueries.updateStudent(name = student.name, id = student.id)
        if (updatedRows == 0L) classesQueries.insertStudent(id = student.id, name = student.name)
    }

    private fun toStudent(row: DbStudent): Student = Student(id = row.id, name = row.name)
}
