package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.features.rubric.components.currentCriteriaTreeLayout
import org.koin.compose.viewmodel.koinViewModel

/** Thin stateful route of the grading destination (#21 placeholder; #22/#23 grow it). */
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
    GradeStudentPlaceholderContent(
        uiState = uiState,
        layout = currentCriteriaTreeLayout(),
        onBack = dropUnlessResumed(block = onBack),
        modifier = modifier,
    )
}
