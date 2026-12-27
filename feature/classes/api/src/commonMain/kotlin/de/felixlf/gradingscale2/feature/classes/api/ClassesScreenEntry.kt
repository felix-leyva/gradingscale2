package de.felixlf.gradingscale2.feature.classes.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The list of classes, the first screen of the part Classes. Navigation stays router-owned: on the phone the screen
 * reports opening a class / All students and composeApp opens the route; on the desktop the same taps select a pane
 * inside the screen (no route change). [onOpenEvaluation] answers a row of a class's Evaluations card and opens it in
 * Evaluations; the class stays open here.
 */
fun interface ClassesScreenEntry {
    @Composable
    operator fun invoke(
        modifier: Modifier,
        onOpenClass: (classId: String) -> Unit,
        onOpenAllStudents: () -> Unit,
        onOpenEvaluation: (evaluationId: String) -> Unit,
        /** "Export grades": a window of the export feature. It closes itself; its message then shows on this screen. */
        exportWindow: @Composable (classId: String, onDismiss: () -> Unit) -> Unit,
    )
}
