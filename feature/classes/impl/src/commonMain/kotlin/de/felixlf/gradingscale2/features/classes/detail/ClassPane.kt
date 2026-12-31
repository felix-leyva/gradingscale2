package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.addstudents.AddStudentsWindow
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.koin.compose.viewmodel.koinViewModel

/**
 * The class as the desktop pane of the list of classes. Unkeyed ViewModel: one instance reused across class switches, reset by Load.
 * key(classId) recreates the name and quick-add fields per class. Never hosts a snackbar (the list's screen does). Export and Copy open
 * windows of the list ([onExportGrades], [onCopyToNewClass]), and so does a student ([onOpenStudent]), whose dialog shows snackbars;
 * Archive → [onClosed] with the id of the closed class, which is not always [classId] (the event waits while the pane is off screen).
 */
@Composable
internal fun ClassPane(
    classId: String,
    onClosed: (classId: String) -> Unit,
    onExportGrades: (classId: String) -> Unit,
    onCopyToNewClass: (classId: String) -> Unit,
    onOpenStudent: (studentId: String) -> Unit,
    onOpenEvaluation: (evaluationId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(classId) { viewModel.sendCommand(ClassCommand.Load(classId)) }
    ClassEffects(viewModel = viewModel, onClosed = onClosed, onCreated = {})
    key(classId) {
        // Until Load(classId) has run, the state still belongs to the previous class: never show it under the new key.
        val shown = if (uiState.classId == classId) uiState else ClassUIState.Loading
        ClassDesktopContent(
            uiState = shown,
            onCommand = viewModel::sendCommand,
            onExportGrades = { onExportGrades(classId) },
            onCopyToNewClass = { onCopyToNewClass(classId) },
            onOpenStudent = onOpenStudent,
            onOpenEvaluation = onOpenEvaluation,
            modifier = modifier,
        )
        shown.addStudents?.let { addStudents ->
            AddStudentsWindow(addStudents, AdaptiveLayout.Desktop) { viewModel.sendCommand(ClassCommand.AddStudents(it)) }
        }
    }
}
