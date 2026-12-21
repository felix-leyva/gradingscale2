package de.felixlf.gradingscale2.entities.features.rubric.students

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.EvaluationEdit
import kotlinx.collections.immutable.toPersistentList

/**
 * In-memory stand-in for what EditEvaluationUseCase persists (#44 bridge): restores and additions append, because the
 * class owns roster order; unknown student ids leave the evaluation unchanged.
 */
internal object FakeEvaluationEdits {
    fun apply(evaluation: Evaluation, edit: EvaluationEdit, newStudentId: () -> String): Evaluation = when (edit) {
        is EvaluationEdit.Rename -> evaluation.copy(name = edit.name.trim(), className = edit.groupName.trim())
        is EvaluationEdit.AddStudents -> evaluation.copy(
            students = evaluation.students.addAll(edit.names.map { name -> RosterStudent(Student(id = newStudentId(), name = name)) }),
        )
        is EvaluationEdit.RenameStudent -> evaluation.copy(
            students = evaluation.students
                .map { entry ->
                    if (entry.student.id == edit.studentId) entry.copy(student = entry.student.copy(name = edit.name.trim())) else entry
                }
                .toPersistentList(),
        )
        is EvaluationEdit.RemoveStudent -> evaluation.copy(students = evaluation.students.removeAll { it.student.id == edit.studentId })
        is EvaluationEdit.RestoreStudent ->
            if (evaluation.students.any { it.student.id == edit.student.id }) {
                evaluation
            } else {
                evaluation.copy(students = evaluation.students.add(RosterStudent(edit.student)))
            }
    }
}
