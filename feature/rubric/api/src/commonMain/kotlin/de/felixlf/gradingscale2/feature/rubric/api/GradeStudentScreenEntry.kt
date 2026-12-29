package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The grading destination. [studentId] is the student shown first; the screen switches students itself. */
fun interface GradeStudentScreenEntry {
    @Composable
    operator fun invoke(
        evaluationId: String,
        studentId: String,
        modifier: Modifier,
        onBack: () -> Unit,
        /** "Export" of the desktop layout, as in [EvaluationScreenEntry]. */
        exportWindow: @Composable (evaluationId: String, onDismiss: () -> Unit) -> Unit,
    )
}
