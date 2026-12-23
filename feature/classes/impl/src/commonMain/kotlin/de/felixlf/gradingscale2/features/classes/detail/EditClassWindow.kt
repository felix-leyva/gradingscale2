package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.features.classes.addstudents.AddStudentsWindow
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSheetDefaults
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSnackbarHost
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * "Edit class" for other features: the class page's UIModel in a window. Add students replaces it while it is open and
 * comes back to it, so there is one window at a time. The ViewModel belongs to the caller's screen, not to the window,
 * so a name typed just before closing is still written.
 */
@Composable
internal fun EditClassWindow(
    classId: String,
    onDismiss: () -> Unit,
    viewModel: ClassViewModel = koinViewModel(key = "edit-class-window/$classId"),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layout = currentAdaptiveLayout()
    val snackbarHostState = koinInject<SnackbarHostState>()
    LaunchedEffect(classId) { viewModel.sendCommand(ClassCommand.Load(classId)) }
    val addStudents = uiState.addStudents
    if (addStudents != null) {
        AddStudentsWindow(addStudents, layout) { viewModel.sendCommand(ClassCommand.AddStudents(it)) }
    } else {
        AdaptiveModal(
            layout = layout,
            onDismissRequest = onDismiss,
            maxWidth = if (layout == AdaptiveLayout.Desktop) DIALOG_WIDTH else AppSheetDefaults.DialogMaxWidth,
        ) {
            EditClassWindowContent(
                uiState = uiState,
                layout = layout,
                onCommand = viewModel::sendCommand,
                onClose = onDismiss,
                snackbarHost = { AppSnackbarHost(layout = layout, snackbarHostState = snackbarHostState) },
            )
        }
    }
}

private val DIALOG_WIDTH = 560.dp
