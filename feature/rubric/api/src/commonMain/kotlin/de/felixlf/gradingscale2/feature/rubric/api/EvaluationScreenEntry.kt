package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * One evaluation's details and students. [onBack] is also used after "Delete evaluation" succeeded;
 * [onStartGrading] answers "Start grading" / "Continue with …" (next student who is not finished) and a tapped student row.
 */
fun interface EvaluationScreenEntry {
    @Composable
    operator fun invoke(
        evaluationId: String,
        modifier: Modifier,
        onBack: () -> Unit,
        onStartGrading: (evaluationId: String, studentId: String) -> Unit,
        /**
         * "Edit class": the roster belongs to the class (§5.5). A window over the evaluation, because opening the class
         * page from here made a circle of screens. It shows the app's snackbars while it is open.
         */
        editClassWindow: @Composable (classId: String, onDismiss: () -> Unit) -> Unit,
        /** "Export results": a window of the export feature. It closes itself; its message then shows on this screen. */
        exportWindow: @Composable (evaluationId: String, onDismiss: () -> Unit) -> Unit,
    )
}
