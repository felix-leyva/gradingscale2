package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.features.classes.addstudents.AddStudentsWindow
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSnackbarHost
import de.felixlf.gradingscale2.uicomponents.adaptive.belowEditingTopBar
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.rememberIsResumed
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * The class as a route (phone; a pushed route at desktop width shows the desktop body full width under a Back). Owns its
 * snackbar host. Archive / Delete close their own route; a copy replaces it ([onOpenClass] = replace, OQ-13 A).
 */
@Composable
internal fun ClassScreen(
    classId: String,
    onBack: () -> Unit,
    onOpenClass: (classId: String) -> Unit,
    onOpenEvaluation: (evaluationId: String) -> Unit,
    exportWindow: @Composable (classId: String, onDismiss: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClassViewModel = koinViewModel(key = classId),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layout = currentAdaptiveLayout()
    val snackbarHostState = koinInject<SnackbarHostState>()
    val isResumed = rememberIsResumed()
    var overlay by remember { mutableStateOf<ClassOverlay?>(null) }
    LaunchedEffect(classId) { viewModel.sendCommand(ClassCommand.Load(classId)) }
    ClassEffects(
        viewModel = viewModel,
        onClosed = { onBack() },
        onCreated = { newId ->
            overlay = null
            onOpenClass(newId)
        },
    )
    val openEvaluation: (String) -> Unit = { if (isResumed()) onOpenEvaluation(it) }
    if (layout == AdaptiveLayout.Phone) {
        ClassPhoneContent(
            uiState = uiState,
            onCommand = viewModel::sendCommand,
            onBack = dropUnlessResumed(block = onBack),
            onMoreActions = { overlay = ClassOverlay.Actions },
            onOpenEvaluation = openEvaluation,
            modifier = modifier,
            snackbarHost = { AppSnackbarHost(layout = layout, snackbarHostState = snackbarHostState) },
        )
    } else {
        Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box {
                ClassRouteDesktopContent(
                    uiState = uiState,
                    onBack = dropUnlessResumed(block = onBack),
                    onCommand = viewModel::sendCommand,
                    onExportGrades = { overlay = ClassOverlay.ExportGrades },
                    onCopyToNewClass = { overlay = ClassOverlay.CopyToNewClass },
                    onOpenEvaluation = openEvaluation,
                )
                AppSnackbarHost(
                    layout = layout,
                    snackbarHostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomStart).belowEditingTopBar(),
                )
            }
        }
    }
    ClassOverlayWindows(
        overlay = overlay,
        uiState = uiState,
        layout = layout,
        onOverlayChange = { overlay = it },
        onCommand = viewModel::sendCommand,
        exportWindow = exportWindow,
    )
    uiState.addStudents?.let { addStudents ->
        AddStudentsWindow(addStudents, layout) { viewModel.sendCommand(ClassCommand.AddStudents(it)) }
    }
}
