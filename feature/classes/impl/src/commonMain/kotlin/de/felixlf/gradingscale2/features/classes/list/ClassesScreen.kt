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
import de.felixlf.gradingscale2.features.classes.detail.ClassPane
import de.felixlf.gradingscale2.features.classes.newclass.NewClassOverlayHost
import de.felixlf.gradingscale2.features.classes.students.AllStudentsPlaceholder
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSnackbarHost
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.rememberIsResumed
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * The Classes tab. Phone: the class cards, taps push routes (guarded). Desktop: left navigation + the stateful pane
 * of the selection. Owns the tab's only snackbar host and the New class window; ClassCreated (async, not guarded)
 * closes the window and, on the phone, opens the new class.
 */
@Composable
internal fun ClassesScreen(
    onOpenClass: (classId: String) -> Unit,
    onOpenAllStudents: () -> Unit,
    onOpenEvaluation: (evaluationId: String) -> Unit,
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
        ClassesDesktopContent(
            uiState = uiState,
            isArchivedExpanded = isArchivedExpanded,
            onSelect = { viewModel.sendCommand(ClassesCommand.Select(it)) },
            onToggleArchived = { isArchivedExpanded = !isArchivedExpanded },
            onNewClass = { overlay = ClassesOverlay.NewClass(copyFromClassId = null) },
            modifier = modifier,
            snackbarHost = snackbarHost,
        ) { selection ->
            when (selection) {
                is ClassesSelection.Class -> ClassPane(
                    classId = selection.classId,
                    onClosed = { viewModel.sendCommand(ClassesCommand.SelectNextActive(selection.classId)) },
                    onCopyToNewClass = { overlay = ClassesOverlay.NewClass(copyFromClassId = it) },
                    onOpenEvaluation = { if (isResumed()) onOpenEvaluation(it) },
                )
                ClassesSelection.AllStudents -> AllStudentsPlaceholder(onBack = null)
            }
        }
    }
    (overlay as? ClassesOverlay.NewClass)?.let { newClass ->
        NewClassOverlayHost(
            layout = layout,
            sources = uiState.copySources,
            copyFromClassId = newClass.copyFromClassId,
            isCreating = uiState.isCreating,
            onCreate = { name, copyFromClassId -> viewModel.sendCommand(ClassesCommand.CreateClass(name, copyFromClassId)) },
            onDismiss = { overlay = null },
        )
    }
}
