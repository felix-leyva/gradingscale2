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
    /** "Edit class": the students belong to the class, so its window adds and removes them. */
    val onEditClass: () -> Unit = {},
)
