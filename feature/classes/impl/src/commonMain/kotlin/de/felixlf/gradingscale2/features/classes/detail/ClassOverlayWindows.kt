package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.newclass.NewClassOverlayHost
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AppModalBottomSheet

/**
 * The class screen's windows: the ⋮ actions sheet and New class in copy mode. Choosing an action closes the sheet
 * first; Archive / Delete then pop the route through the Closed event, a copy replaces it through ClassCreated.
 */
@Composable
internal fun ClassOverlayWindows(
    overlay: ClassOverlay?,
    uiState: ClassUIState,
    layout: AdaptiveLayout,
    onOverlayChange: (ClassOverlay?) -> Unit,
    onCommand: (ClassCommand) -> Unit,
) {
    when (overlay) {
        null -> Unit
        ClassOverlay.Actions -> AppModalBottomSheet(onDismissRequest = { onOverlayChange(null) }) {
            ClassActionsSheetContent(
                uiState = uiState,
                onCopyToNewClass = { onOverlayChange(ClassOverlay.CopyToNewClass) },
                onSetArchived = { archived ->
                    onOverlayChange(null)
                    onCommand(ClassCommand.SetArchived(archived))
                },
                onDelete = {
                    onOverlayChange(null)
                    onCommand(ClassCommand.Delete)
                },
            )
        }
        ClassOverlay.CopyToNewClass -> NewClassOverlayHost(
            layout = layout,
            sources = uiState.copySources,
            copyFromClassId = uiState.classId,
            isCreating = uiState.isBusy,
            onCreate = { name, copyFromClassId -> onCommand(ClassCommand.CreateClass(name, copyFromClassId)) },
            onDismiss = { onOverlayChange(null) },
        )
    }
}
