package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.toPersistentList

/** Pure student-list and detail edits of an evaluation (#21); persistence and serialisation live in the use case. */
object EvaluationEditor {
    /**
     * Pure apart from [newStudentId], which the use case backs with RubricIdGenerator: student ids key grades, so they
     * are generated once, here, and never by UI code. Unknown student ids leave the evaluation unchanged (the row may
     * already be gone when a late tap arrives).
     */
    fun apply(evaluation: Evaluation, edit: EvaluationEdit, newStudentId: () -> String): Evaluation = when (edit) {
        is EvaluationEdit.Rename -> evaluation.copy(name = edit.name.trim(), groupName = edit.groupName.trim())
        is EvaluationEdit.AddStudents -> evaluation.copy(
            students = evaluation.students.addAll(edit.names.map { name -> Student(id = newStudentId(), name = name) }),
        )
        is EvaluationEdit.RenameStudent -> evaluation.copy(
            students = evaluation.students
                .map { student -> if (student.id == edit.studentId) student.copy(name = edit.name.trim()) else student }
                .toPersistentList(),
        )
        is EvaluationEdit.RemoveStudent -> evaluation.copy(students = evaluation.students.removeAll { it.id == edit.studentId })
        is EvaluationEdit.RestoreStudent -> restore(evaluation, edit)
    }

    private fun restore(evaluation: Evaluation, edit: EvaluationEdit.RestoreStudent): Evaluation {
        val students = evaluation.students
        if (students.any { it.id == edit.student.id }) return evaluation
        return evaluation.copy(students = students.add(edit.index.coerceIn(0, students.size), edit.student))
    }
}
