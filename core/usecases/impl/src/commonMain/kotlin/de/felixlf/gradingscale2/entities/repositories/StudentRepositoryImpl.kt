package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.StudentDao
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

internal class StudentRepositoryImpl(
    private val studentDao: StudentDao,
) : StudentRepository {
    override fun getAllStudents(): Flow<ImmutableList<Student>> =
        studentDao.getAllStudents()
            .retryTransientErrors("all students")
            .distinctUntilChanged()

    override fun getStudentById(id: String): Flow<Student?> =
        studentDao.getStudentById(id)
            .retryTransientErrors("student $id")
            .distinctUntilChanged()

    override suspend fun upsertStudents(students: Collection<Student>): Option<Unit> = studentDao.upsertStudents(students)

    override suspend fun deleteStudent(studentId: String): Option<DeletedStudent> = studentDao.deleteStudent(studentId)

    override suspend fun restoreStudent(deleted: DeletedStudent): Option<Unit> = studentDao.restoreStudent(deleted)
}
