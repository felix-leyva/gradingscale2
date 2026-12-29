package de.felixlf.gradingscale2.feature.account.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

/**
 * Sheet or panel with "What sync changed": what sync did by itself, until the teacher has seen it. Only composeApp may
 * navigate, so it hands in where the actions lead.
 */
fun interface SyncChangesWindowEntry {
    /**
     * [railWidth] is that of the navigation rail beside which the panel stands; null in a window without a rail, which gets
     * a sheet. [onOpenRubric] and [onOpenClass] replace [onDismiss]: the window has to close before the app shows the screen.
     */
    @Composable
    operator fun invoke(
        railWidth: Dp?,
        onDismiss: () -> Unit,
        onOpenRubric: (rubricId: String) -> Unit,
        onOpenClass: (classId: String) -> Unit,
    )
}
