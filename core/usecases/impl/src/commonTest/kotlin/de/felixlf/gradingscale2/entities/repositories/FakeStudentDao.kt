package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.StudentDao
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

internal class FakeStudentDao(
    private val state: FakeRubricStateHolder,
) : StudentDao {
    override fun getAllStudents(): Flow<ImmutableList<Student>> = state.snapshot.map { it.students }.distinctUntilChanged()

    override fun getStudentById(id: String): Flow<Student?> =
        state.snapshot.map { snap -> snap.students.firstOrNull { it.id == id } }.distinctUntilChanged()

    override suspend fun upsertStudents(students: Collection<Student>): Option<Unit> = option {
        state.writes += "upsertStudents"
        ensure(!state.shouldFail)
        val byId = students.associateBy { it.id }
        state.snapshot.update { current ->
            val known = current.students.map { it.id }.toSet()
            val renamed = current.students.map { byId[it.id] ?: it }
            current.copy(students = (renamed + students.filterNot { it.id in known }).toImmutableList())
        }
    }

    override suspend fun deleteStudent(studentId: String): Option<Unit> = option {
        state.writes += "deleteStudent"
        ensure(!state.shouldFail)
        ensure(state.snapshot.value.students.any { it.id == studentId })
        state.snapshot.update { current ->
            current.copy(
                students = current.students.filterNot { it.id == studentId }.toImmutableList(),
                classes = current.classes.map { it.copy(studentIds = it.studentIds.remove(studentId)) }.toImmutableList(),
                evaluations = current.evaluations
                    .map { evaluation ->
                        evaluation.copy(
                            students = evaluation.students.filterNot { it.student.id == studentId }.toPersistentList(),
                        )
                    }
                    .toImmutableList(),
                grades = current.grades.filterNot { it.studentId == studentId }.toImmutableList(),
            )
        }
    }
}
