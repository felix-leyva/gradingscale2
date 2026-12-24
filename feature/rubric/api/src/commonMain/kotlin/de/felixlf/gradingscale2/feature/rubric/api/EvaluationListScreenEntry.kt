package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * All evaluations, the first screen of the part Evaluations. Router-owned navigation, as for the editor: the screen
 * reports outcomes, composeApp changes the back stack.
 * [onStartGrading] answers "Start" / "Continue" of a row with its next student, and a new evaluation;
 * [onOpenEvaluation] answers a tap on the row, and a new evaluation whose class has no students.
 * [onNewRubric] answers the button of the empty list while there is no rubric to grade with. It opens the wizard, or only
 * shows Rubrics while something is open there ([isRubricOpen], then the button says "Continue"); it never closes anything.
 * [newClassWindow] is the classes feature's New class window: composeApp supplies it, so rubric never depends on that
 * feature. It is composed only while the "New evaluation" form asked for a new class.
 */
fun interface EvaluationListScreenEntry {
    @Composable
    operator fun invoke(
        modifier: Modifier,
        onOpenEvaluation: (evaluationId: String) -> Unit,
        onStartGrading: (evaluationId: String, studentId: String) -> Unit,
        isRubricOpen: Boolean,
        onNewRubric: () -> Unit,
        newClassWindow: @Composable (onCreated: (classId: String) -> Unit, onDismiss: () -> Unit) -> Unit,
    )
}
