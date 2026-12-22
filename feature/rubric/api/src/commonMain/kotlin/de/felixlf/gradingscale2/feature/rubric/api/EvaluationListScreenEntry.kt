package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Router-owned navigation, as for the editor: the screen reports outcomes, composeApp changes the back stack.
 * [onStartGrading] answers "Start grading" and a row with students, at the evaluation's first student (OQ-8);
 * [onOpenEvaluation] answers the edit (pencil) action, and both others when the evaluation has no students.
 * [newClassWindow] is the classes feature's New class window: composeApp supplies it, so rubric never depends on that
 * feature. It is composed only while the "New evaluation" form asked for a new class.
 */
fun interface EvaluationListScreenEntry {
    @Composable
    operator fun invoke(
        rubricId: String,
        modifier: Modifier,
        onBack: () -> Unit,
        onOpenEvaluation: (evaluationId: String) -> Unit,
        onStartGrading: (evaluationId: String, studentId: String) -> Unit,
        newClassWindow: @Composable (onCreated: (classId: String) -> Unit, onDismiss: () -> Unit) -> Unit,
    )
}
