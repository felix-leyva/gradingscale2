package de.felixlf.gradingscale2.features.classes.list

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesCommand
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesSelection
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIEvent
import de.felixlf.gradingscale2.entities.features.classes.students.AllStudentsCommand
import de.felixlf.gradingscale2.features.classes.detail.ClassPane
import de.felixlf.gradingscale2.features.classes.newclass.NewClassOverlayHost
import de.felixlf.gradingscale2.features.classes.students.AllStudentsPane
import de.felixlf.gradingscale2.features.classes.students.AllStudentsViewModel
import de.felixlf.gradingscale2.features.classes.students.ClassStudentWindows
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSnackbarHost
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.rememberIsResumed
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * The list of classes, first screen of the part Classes. Phone: the class cards, taps push routes (guarded). Desktop:
 * left navigation + the stateful pane of the selection. Owns the part's only snackbar host and the New class window.
 * On desktop the student opened in a class is a dialog of this screen. ClassCreated (async, not
 * guarded) closes the window and, on the phone, opens the new class.
 */
@Composable
internal fun ClassesScreen(
    onOpenClass: (classId: String) -> Unit,
    onOpenAllStudents: () -> Unit,
    onOpenEvaluation: (evaluationId: String) -> Unit,
    exportWindow: @Composable (classId: String, onDismiss: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassesViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layout = currentAdaptiveLayout()
    val snackbarHostState = koinInject<SnackbarHostState>()
    val isResumed = rememberIsResumed()
    var isArchivedExpanded by rememberSaveable { mutableStateOf(false) }
    var overlay by remember { mutableStateOf<ClassesOverlay?>(null) }
    val currentLayout by rememberUpdatedState(layout)
    val currentOnOpenClass by rememberUpdatedState(onOpenClass)
    val events = remember(viewModel) { viewModel.eventFlow() }
    ObserveAsEvents(events) { event ->
        when (event) {
            is ClassesUIEvent.ClassCreated -> {
                overlay = null
                if (currentLayout == AdaptiveLayout.Phone) currentOnOpenClass(event.classId)
            }
        }
    }
    val snackbarHost: @Composable () -> Unit = { AppSnackbarHost(layout = layout, snackbarHostState = snackbarHostState) }
    if (layout == AdaptiveLayout.Phone) {
        ClassesPhoneContent(
            uiState = uiState,
            isArchivedExpanded = isArchivedExpanded,
            onOpenClass = { if (isResumed()) onOpenClass(it) },
            onOpenAllStudents = { if (isResumed()) onOpenAllStudents() },
            onToggleArchived = { isArchivedExpanded = !isArchivedExpanded },
            onNewClass = { overlay = ClassesOverlay.NewClass(copyFromClassId = null) },
            modifier = modifier,
            snackbarHost = snackbarHost,
        )
    } else {
        // Keyed: AllStudentsPane has the unkeyed one in the same store, and a tap in a class must not open the student there.
        val studentViewModel: AllStudentsViewModel = koinViewModel(key = "class-student")
        val studentState by studentViewModel.uiState.collectAsStateWithLifecycle()
        ClassesDesktopContent(
            uiState = uiState,
            isArchivedExpanded = isArchivedExpanded,
            onSelect = { viewModel.sendCommand(ClassesCommand.Select(it)) },
            onToggleArchived = { isArchivedExpanded = !isArchivedExpanded },
            onNewClass = { overlay = ClassesOverlay.NewClass(copyFromClassId = null) },
            modifier = modifier,
            snackbarHost = { if (studentState.selected == null) snackbarHost() },
        ) { selection ->
            when (selection) {
                is ClassesSelection.Class -> ClassPane(
                    classId = selection.classId,
                    onClosed = { viewModel.sendCommand(ClassesCommand.SelectNextActive(it)) },
                    onExportGrades = { overlay = ClassesOverlay.ExportGrades(it) },
                    onCopyToNewClass = { overlay = ClassesOverlay.NewClass(copyFromClassId = it) },
                    onOpenStudent = { studentViewModel.sendCommand(AllStudentsCommand.Select(it)) },
                    onOpenEvaluation = { if (isResumed()) onOpenEvaluation(it) },
                )
                ClassesSelection.AllStudents -> AllStudentsPane()
            }
        }
        ClassStudentWindows(studentState, layout, studentViewModel::sendCommand, snackbarHost)
    }
    when (val open = overlay) {
        null -> Unit
        is ClassesOverlay.NewClass -> NewClassOverlayHost(
            layout = layout,
            sources = uiState.copySources,
            copyFromClassId = open.copyFromClassId,
            isCreating = uiState.isCreating,
            onCreate = { name, copyFromClassId -> viewModel.sendCommand(ClassesCommand.CreateClass(name, copyFromClassId)) },
            onDismiss = { overlay = null },
        )
        is ClassesOverlay.ExportGrades -> exportWindow(open.classId) { overlay = null }
    }
}
