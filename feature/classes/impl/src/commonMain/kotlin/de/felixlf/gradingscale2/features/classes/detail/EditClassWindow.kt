package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsCommand
import de.felixlf.gradingscale2.features.classes.addstudents.AddStudentsWindow
import de.felixlf.gradingscale2.features.classes.students.AllStudentsViewModel
import de.felixlf.gradingscale2.features.classes.students.ClassStudentWindows
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSheetDefaults
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSnackbarHost
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * "Edit class" for other features: the class page's UIModel in a window. Add students and a tapped student replace it while
 * they are open and come back to it, so there is one window at a time. The ViewModels belong to the caller's screen, not to
 * the window, so a name typed just before closing is still written; for that reason the window leaves its student by itself:
 * a caller that forgets the open window (a recreated activity) would else open the next one in the old student.
 */
@Composable
internal fun EditClassWindow(
    classId: String,
    onDismiss: () -> Unit,
    viewModel: ClassViewModel = koinViewModel(key = "edit-class-window/$classId"),
    studentViewModel: AllStudentsViewModel = koinViewModel(key = "edit-class-window/student"),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val studentState by studentViewModel.uiState.collectAsStateWithLifecycle()
    val layout = currentAdaptiveLayout()
    val snackbarHostState = koinInject<SnackbarHostState>()
    LaunchedEffect(classId) { viewModel.sendCommand(ClassCommand.Load(classId)) }
    DisposableEffect(studentViewModel) { onDispose { studentViewModel.sendCommand(AllStudentsCommand.Select(null)) } }
    // Here and not in the window, so the list is still where it was when a student or Add students closes.
    val listState = rememberLazyListState()
    val snackbarHost: @Composable () -> Unit = { AppSnackbarHost(layout = layout, snackbarHostState = snackbarHostState) }
    val addStudents = uiState.addStudents
    if (addStudents != null) {
        AddStudentsWindow(addStudents, layout) { viewModel.sendCommand(ClassCommand.AddStudents(it)) }
    } else if (studentState.selected != null) {
        ClassStudentWindows(studentState, layout, studentViewModel::sendCommand, snackbarHost)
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
                onOpenStudent = { studentViewModel.sendCommand(AllStudentsCommand.Select(it)) },
                onClose = onDismiss,
                listState = listState,
                snackbarHost = snackbarHost,
            )
        }
    }
}

private val DIALOG_WIDTH = 560.dp
