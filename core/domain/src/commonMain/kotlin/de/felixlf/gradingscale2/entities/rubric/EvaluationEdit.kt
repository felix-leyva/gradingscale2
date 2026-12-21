package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList

/**
 * One teacher action on an evaluation's details or student list. Until #22 the use case maps each edit onto one atomic
 * write of the evaluation's class (rename and removal therefore act on the shared class).
 */
sealed interface EvaluationEdit {
    /** Name and class/group, trimmed; blank stays allowed and is only marked ("Name missing", OQ-12). */
    data class Rename(val name: String, val groupName: String) : EvaluationEdit

    /** Appends [names] in order with fresh ids; callers pass StudentNameParser output (no blank entries). */
    data class AddStudents(val names: ImmutableList<String>) : EvaluationEdit

    /** [name] is trimmed like Rename; blank stays allowed and is only marked (OQ-12). */
    data class RenameStudent(val studentId: String, val name: String) : EvaluationEdit

    /** Deletes the student's grades in this evaluation too, so the UI confirms graded students. */
    data class RemoveStudent(val studentId: String) : EvaluationEdit

    /** Undo of an ungraded removal: re-adds the same id to the class (appended; [index] is ignored since classes own order). */
    data class RestoreStudent(val student: Student, val index: Int) : EvaluationEdit
}
