package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.StudentDao
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.DeletedRosterEntry
import de.felixlf.gradingscale2.entities.models.rubric.DeletedStudent
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Same snapshot and 5 restore steps as StudentDaoImpl / StudentRestoreStoreMutations, kept small for use-case tests. */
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

    override suspend fun deleteStudent(studentId: String): Option<DeletedStudent> = option {
        state.writes += "deleteStudent"
        ensure(!state.shouldFail)
        val current = state.snapshot.value
        val student = ensureNotNull(current.students.firstOrNull { it.id == studentId })
        val deleted = DeletedStudent(
            student = student,
            classIds = current.classes.filter { studentId in it.studentIds }.map { it.id }.toImmutableList(),
            rosterEntries = current.evaluations
                .mapNotNull { evaluation ->
                    evaluation.students.firstOrNull { it.student.id == studentId }?.let { DeletedRosterEntry(evaluation.id, it.leftClass) }
                }
                .toImmutableList(),
            grades = current.grades.filter { it.studentId == studentId }.toImmutableList(),
        )
        state.snapshot.value = current.copy(
            students = current.students.filterNot { it.id == studentId }.toImmutableList(),
            classes = current.classes.map { it.copy(studentIds = it.studentIds.remove(studentId)) }.toImmutableList(),
            evaluations = current.evaluations
                .map { evaluation ->
                    evaluation.copy(students = evaluation.students.filterNot { it.student.id == studentId }.toPersistentList())
                }
                .toImmutableList(),
            grades = current.grades.filterNot { it.studentId == studentId }.toImmutableList(),
        )
        deleted
    }

    override suspend fun restoreStudent(deleted: DeletedStudent): Option<Unit> = option {
        state.writes += "restoreStudent"
        ensure(!state.shouldFail)
        val current = state.snapshot.value
        val student = deleted.student
        ensure(current.students.none { it.id == student.id })
        val withRoster = deleted.rosterEntries.fold(
            current.copy(students = (current.students + student).toImmutableList()),
        ) { snap, entry ->
            snap.copy(evaluations = snap.evaluations.map { appendRow(it, entry, student) }.toImmutableList())
        }
        val withMemberships = deleted.classIds
            .filter { classId -> withRoster.classes.any { it.id == classId } }
            .fold(withRoster) { snap, classId ->
                val classes = snap.classes.map { if (it.id == classId) it.copy(studentIds = it.studentIds.add(student.id)) else it }
                FakeClassRoster.sync(snap.copy(classes = classes.toImmutableList()), classId, listOf(student.id), emptyList())
            }
        val withGrades = withMemberships.copy(
            grades = (withMemberships.grades + deleted.grades.filter { isValidTarget(withMemberships, it) }).toImmutableList(),
        )
        state.snapshot.value = withGrades.copy(
            evaluations = withGrades.evaluations.map {
                dropUngradedLeaver(withGrades, it, student.id)
            }.toImmutableList(),
        )
    }

    private fun appendRow(evaluation: Evaluation, entry: DeletedRosterEntry, student: Student): Evaluation =
        if (evaluation.id == entry.evaluationId) {
            evaluation.copy(
                students = evaluation.students.add(RosterStudent(student, entry.leftClass)),
            )
        } else {
            evaluation
        }

    private fun isValidTarget(snapshot: FakeRubricSnapshot, grade: CriterionGrade): Boolean {
        val evaluation = snapshot.evaluations.firstOrNull { it.id == grade.evaluationId } ?: return false
        val rubric = snapshot.rubrics.firstOrNull { it.id == evaluation.rubricId } ?: return false
        return evaluation.students.any { it.student.id == grade.studentId } && grade.criterionId in rubric.leafCriterionIds
    }

    private fun dropUngradedLeaver(snapshot: FakeRubricSnapshot, evaluation: Evaluation, studentId: String): Evaluation {
        val graded = snapshot.grades.any { it.evaluationId == evaluation.id && it.studentId == studentId }
        return evaluation.copy(
            students = evaluation.students.filterNot {
                it.student.id == studentId && it.leftClass && !graded
            }.toPersistentList(),
        )
    }
}
