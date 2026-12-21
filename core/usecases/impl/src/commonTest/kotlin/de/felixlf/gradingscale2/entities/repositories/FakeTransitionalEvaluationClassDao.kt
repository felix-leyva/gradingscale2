package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.TransitionalEvaluationClassDao
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

internal class FakeTransitionalEvaluationClassDao(
    private val state: FakeRubricStateHolder,
) : TransitionalEvaluationClassDao {
    override suspend fun removeRosterStudent(evaluationId: String, studentId: String): Option<Unit> = option {
        state.writes += "removeRosterStudent"
        ensure(!state.shouldFail)
        val snap = state.snapshot.value
        val evaluation = ensureNotNull(snap.evaluations.firstOrNull { it.id == evaluationId })
        ensure(evaluation.students.any { it.student.id == studentId })
        val withoutRow = snap.copy(
            evaluations = snap.evaluations.map { item ->
                if (item.id == evaluationId) {
                    item.copy(
                        students = item.students.filterNot { it.student.id == studentId }.toPersistentList(),
                    )
                } else {
                    item
                }
            }.toImmutableList(),
            grades = snap.grades.filterNot { it.evaluationId == evaluationId && it.studentId == studentId }.toImmutableList(),
        )
        val schoolClass = snap.classes.firstOrNull { it.id == evaluation.classId }
        state.snapshot.value = if (schoolClass == null || studentId !in schoolClass.studentIds) {
            withoutRow
        } else {
            val classes = withoutRow.classes.map { item ->
                if (item.id == schoolClass.id) item.copy(studentIds = item.studentIds.remove(studentId)) else item
            }
            FakeClassRoster.sync(withoutRow.copy(classes = classes.toImmutableList()), schoolClass.id, emptyList(), listOf(studentId))
        }
    }

    override suspend fun updateDetails(evaluationId: String, name: String, className: String): Option<Unit> = option {
        state.writes += "updateDetails"
        ensure(!state.shouldFail)
        val snap = state.snapshot.value
        val evaluation = ensureNotNull(snap.evaluations.firstOrNull { it.id == evaluationId })
        state.snapshot.value = snap.copy(
            evaluations = snap.evaluations.map { if (it.id == evaluationId) it.copy(name = name) else it }.toImmutableList(),
            classes = snap.classes.map { if (it.id == evaluation.classId) it.copy(name = className) else it }.toImmutableList(),
        )
    }

    override suspend fun insertWithNewClass(evaluation: Evaluation, newClass: SchoolClass): Option<Unit> = option {
        state.writes += "insertWithNewClass"
        ensure(!state.shouldFail)
        val snap = state.snapshot.value
        ensure(snap.rubrics.any { it.id == evaluation.rubricId } && evaluation.classId == newClass.id)
        ensure(snap.classes.none { it.id == newClass.id })
        val inserted = evaluation.copy(className = "", students = FakeClassRoster.rosterOf(snap, newClass))
        state.snapshot.value = snap.copy(
            classes = (snap.classes + newClass).toImmutableList(),
            evaluations = (snap.evaluations + inserted).toImmutableList(),
        )
    }
}
