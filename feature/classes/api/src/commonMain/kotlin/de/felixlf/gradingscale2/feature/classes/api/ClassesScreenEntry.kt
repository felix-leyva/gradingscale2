package de.felixlf.gradingscale2.feature.classes.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The Classes tab. Navigation stays router-owned: on the phone the screen reports opening a class / All students and
 * composeApp pushes the route; on the desktop the same taps select a pane inside the screen (no route change).
 * [onOpenEvaluation] answers a row of a class's Evaluations card and opens the rubric's evaluation route.
 */
fun interface ClassesScreenEntry {
    @Composable
    operator fun invoke(
        modifier: Modifier,
        onOpenClass: (classId: String) -> Unit,
        onOpenAllStudents: () -> Unit,
        onOpenEvaluation: (evaluationId: String) -> Unit,
    )
}
