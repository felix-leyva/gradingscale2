package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsCommand
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsState
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSheetDefaults

/**
 * Add students as a phone sheet or an 860 dp desktop dialog (canvas). Scrim, drag, Back and Esc close it like the ×.
 * Driven by the UIModel's state alone; windows do not render in previews, so the two bodies have their own.
 */
@Composable
internal fun AddStudentsWindow(state: AddStudentsState, layout: AdaptiveLayout, onCommand: (AddStudentsCommand) -> Unit) {
    val isDesktop = layout == AdaptiveLayout.Desktop
    AdaptiveModal(
        layout = layout,
        onDismissRequest = { onCommand(AddStudentsCommand.Close) },
        maxWidth = if (isDesktop) DIALOG_WIDTH else AppSheetDefaults.DialogMaxWidth,
    ) {
        if (isDesktop) AddStudentsDesktopDialog(state, onCommand) else AddStudentsPhoneSheet(state, onCommand)
    }
}

private val DIALOG_WIDTH = 860.dp
