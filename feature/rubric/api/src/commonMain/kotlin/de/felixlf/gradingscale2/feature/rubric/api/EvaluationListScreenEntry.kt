package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Router-owned navigation, as for the editor: the screen reports outcomes, composeApp changes the back stack.
 * [onOpenEvaluation] answers the created evaluation, the edit (pencil) action and a row without students;
 * [onStartGrading] answers a row with students and opens grading at its first student (OQ-8).
 */
fun interface EvaluationListScreenEntry {
    @Composable
    operator fun invoke(
        rubricId: String,
        modifier: Modifier,
        onBack: () -> Unit,
        onOpenEvaluation: (evaluationId: String) -> Unit,
        onStartGrading: (evaluationId: String, studentId: String) -> Unit,
    )
}
