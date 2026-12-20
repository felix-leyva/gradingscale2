package de.felixlf.gradingscale2.features.rubric.students

import androidx.compose.runtime.Immutable

/** Grouped lambdas of the evaluation layout (EditRubricCallbacks precedent) instead of ten parameters. */
@Immutable
internal data class EvaluationCallbacks(
    val onBack: () -> Unit = {},
    val onEditDetails: () -> Unit = {},
    /** "Start grading": the first student (OQ-8). */
    val onStartGrading: () -> Unit = {},
    /** A tapped student row opens grading for that student. */
    val onOpenStudent: (studentId: String) -> Unit = {},
    /** Opens (id) or closes (null) a row's ⋮ menu. */
    val onStudentMenuChange: (studentId: String?) -> Unit = {},
    val onRenameStudent: (studentId: String) -> Unit = {},
    val onRemoveStudent: (studentId: String) -> Unit = {},
    /** Raw text of the add field; the UIModel parses and ignores blank text. */
    val onAddStudents: (text: String) -> Unit = {},
    val onPaste: () -> Unit = {},
)
