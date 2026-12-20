package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableList

/** One teacher action on an evaluation's details or student list, applied by EvaluationEditor inside one write. */
sealed interface EvaluationEdit {
    /** Name and class/group, trimmed; blank stays allowed and is only marked ("Name missing", OQ-12). */
    data class Rename(val name: String, val groupName: String) : EvaluationEdit

    /** Appends [names] in order with fresh ids; callers pass StudentNameParser output (no blank entries). */
    data class AddStudents(val names: ImmutableList<String>) : EvaluationEdit

    /** [name] is trimmed like Rename; blank stays allowed and is only marked (OQ-12). */
    data class RenameStudent(val studentId: String, val name: String) : EvaluationEdit

    /** Persistence deletes the student's grades with it (EvaluationDao upsert), so the UI confirms graded students. */
    data class RemoveStudent(val studentId: String) : EvaluationEdit

    /** Undo of an ungraded removal: re-inserts the same id at [index] (clamped), no-op if the id is present again. */
    data class RestoreStudent(val student: Student, val index: Int) : EvaluationEdit
}
