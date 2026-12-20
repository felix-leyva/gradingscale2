package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Thin stateful route of the grading destination: phone layout (#22) with the app's snackbar host; the desktop layout
 * keeps #21's placeholder until #23 (OQ-10). System back first closes an open sheet (its own handler), then pops.
 */
@Composable
internal fun GradeStudentScreen(
    evaluationId: String,
    studentId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GradeStudentViewModel = koinViewModel(key = "$evaluationId/$studentId"),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(evaluationId, studentId) { viewModel.sendCommand(GradeStudentCommand.Load(evaluationId, studentId)) }
    val guardedBack = dropUnlessResumed(block = onBack)
    when (val layout = currentCriteriaTreeLayout()) {
        CriteriaTreeLayout.Phone -> GradeStudentPhoneContent(
            uiState = uiState,
            onCommand = viewModel::sendCommand,
            onBack = guardedBack,
            snackbarHostState = koinInject<SnackbarHostState>(),
            modifier = modifier,
        )
        CriteriaTreeLayout.Desktop ->
            GradeStudentPlaceholderContent(uiState = uiState, layout = layout, onBack = guardedBack, modifier = modifier)
    }
}
