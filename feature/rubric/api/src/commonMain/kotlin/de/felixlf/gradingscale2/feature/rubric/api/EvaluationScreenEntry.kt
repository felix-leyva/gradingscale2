package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * One evaluation's details and students. [onBack] is also used after "Delete evaluation" succeeded;
 * [onStartGrading] answers "Start grading" (first student) and a tapped student row.
 */
fun interface EvaluationScreenEntry {
    @Composable
    operator fun invoke(
        evaluationId: String,
        modifier: Modifier,
        onBack: () -> Unit,
        onStartGrading: (evaluationId: String, studentId: String) -> Unit,
    )
}
