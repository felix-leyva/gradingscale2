package de.felixlf.gradingscale2.feature.classes.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * One class (phone route; at desktop width the desktop body fills the window). [onBack] also answers Archive / Delete
 * succeeded; [onOpenClass] answers "Copy to a new class" created, which composeApp handles by replacing this route (the
 * rubric Duplicate precedent), so Back still returns to the list. [onOpenEvaluation] opens the evaluation in Evaluations,
 * this class stays open in Classes.
 */
fun interface ClassScreenEntry {
    @Composable
    operator fun invoke(
        classId: String,
        modifier: Modifier,
        onBack: () -> Unit,
        onOpenClass: (classId: String) -> Unit,
        onOpenEvaluation: (evaluationId: String) -> Unit,
    )
}
