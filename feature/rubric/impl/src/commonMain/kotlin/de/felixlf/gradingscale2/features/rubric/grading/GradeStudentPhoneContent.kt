package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_criteria
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_student_missing
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_unavailable
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Stateless phone grading screen (boards 3 and 32): header, one grey card per main criterion, the result bar, and the
 * app's single snackbar host above the bar. Insets as in EvaluationContent: the entry's scaffold padding already holds
 * the system bars, so neither this Scaffold nor the bar adds them again. Loading, deleted evaluation, unknown student,
 * missing rubric or scale and a rubric without criteria show one centred message under the header and no bar.
 */
@Composable
internal fun GradeStudentPhoneContent(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { GradingPhoneHeader(uiState = uiState, onCommand = onCommand, onBack = onBack) },
        bottomBar = {
            val result = uiState.result
            if (uiState.showsGrading && result != null) {
                GradingResultBar(result, uiState.saveStatus, onOpen = { onCommand(GradeStudentCommand.OpenCalculationSheet) })
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                uiState.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                uiState.showsGrading -> CriteriaList(uiState, onCommand)
                else -> CentredMessage(messageFor(uiState), Modifier.align(Alignment.Center))
            }
        }
    }
    GradingSheets(uiState = uiState, onCommand = onCommand)
}

@Composable
private fun CriteriaList(uiState: GradeStudentUIState, onCommand: (GradeStudentCommand) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(uiState.criteria, key = { it.criterionId }, contentType = { "criterion" }) { item ->
            GradingCriterionCard(item = item, onOpenLeaf = { onCommand(GradeStudentCommand.OpenLevelSheet(it)) })
        }
    }
}

@Composable
private fun CentredMessage(message: StringResource, modifier: Modifier) {
    Text(
        text = stringResource(message),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier.padding(32.dp),
    )
}

private fun messageFor(uiState: GradeStudentUIState): StringResource = when {
    uiState.isMissing -> Res.string.rubric_grading_missing
    uiState.isUnavailable -> Res.string.rubric_grading_unavailable
    uiState.studentName == null -> Res.string.rubric_grading_student_missing
    else -> Res.string.rubric_grading_no_criteria
}

@Composable
private fun GradeStudentPhoneContentPreview(darkTheme: Boolean, uiState: GradeStudentUIState) = AppTheme(darkTheme = darkTheme) {
    GradeStudentPhoneContent(uiState = uiState, onCommand = {}, onBack = {}, snackbarHostState = remember { SnackbarHostState() })
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneLenaPreview() = GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.lena)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneLenaDarkPreview() = GradeStudentPhoneContentPreview(darkTheme = true, uiState = GradingPreviewData.lena)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneAnnaFinalPreview() = GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.anna)

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun GradeStudentPhoneNothingGradedPreview() = GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.paul)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneLoadingPreview() = GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradeStudentUIState.Loading)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneUnavailableDarkPreview() =
    GradeStudentPhoneContentPreview(darkTheme = true, uiState = GradingPreviewData.unavailable)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneNoCriteriaPreview() =
    GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.noCriteria)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneStudentMissingPreview() =
    GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.studentMissing)

@Preview(widthDp = 390, heightDp = 844, fontScale = 1.3f)
@Composable
private fun GradeStudentPhoneLargeFontPreview() = GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.lena)
