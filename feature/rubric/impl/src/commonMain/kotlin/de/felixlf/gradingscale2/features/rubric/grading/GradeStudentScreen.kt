package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradeStudentDesktopContent
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Thin stateful route of the grading destination: phone layout (#22) or desktop grid (#23), both on the same UIModel
 * and the app's snackbar host; the desktop sends only commands the UIModel already has (ChooseLevel / ClearGrade,
 * SetAxesSwapped, the student commands, CloseSheet). System back first closes an open phone sheet (its own handler),
 * then pops. When the window widens with a phone-only sheet open, the sheet is closed once (OQ-5), so a grid click
 * cannot move it unseen.
 */
@Composable
internal fun GradeStudentScreen(
    evaluationId: String,
    studentId: String,
    onBack: () -> Unit,
    exportWindow: @Composable (evaluationId: String, onDismiss: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GradeStudentViewModel = koinViewModel(key = "$evaluationId/$studentId"),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(evaluationId, studentId) { viewModel.sendCommand(GradeStudentCommand.Load(evaluationId, studentId)) }
    val guardedBack = dropUnlessResumed(block = onBack)
    val snackbarHostState = koinInject<SnackbarHostState>()
    val layout = currentCriteriaTreeLayout()
    val closesPhoneSheet = layout == CriteriaTreeLayout.Desktop && uiState.hasPhoneOnlySheet
    LaunchedEffect(closesPhoneSheet) { if (closesPhoneSheet) viewModel.sendCommand(GradeStudentCommand.CloseSheet) }
    var isExporting by remember { mutableStateOf(false) }
    when (layout) {
        CriteriaTreeLayout.Phone -> GradeStudentPhoneContent(
            uiState = uiState,
            onCommand = viewModel::sendCommand,
            onBack = guardedBack,
            snackbarHostState = snackbarHostState,
            modifier = modifier,
        )
        CriteriaTreeLayout.Desktop -> GradeStudentDesktopContent(
            uiState = uiState,
            onCommand = viewModel::sendCommand,
            onBack = guardedBack,
            onExport = { isExporting = true },
            snackbarHostState = snackbarHostState,
            modifier = modifier,
        )
    }
    if (isExporting) exportWindow(evaluationId) { isExporting = false }
}
