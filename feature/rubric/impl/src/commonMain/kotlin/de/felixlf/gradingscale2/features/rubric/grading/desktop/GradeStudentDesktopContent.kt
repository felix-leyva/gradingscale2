package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGrid
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLevelGoneNote
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResultSummary
import de.felixlf.gradingscale2.features.rubric.grading.GradingLevelGoneNoteText
import de.felixlf.gradingscale2.features.rubric.grading.GradingPreviewData
import de.felixlf.gradingscale2.features.rubric.grading.GradingStateMessage
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * Stateless desktop grading screen (boards 06 / 08 / 38): the sticky header, then one vertically scrolling column with
 * the many-levels hint, the grid, the calculation table and the result block. Drives the same GradeStudentUIModel as
 * the phone (#22) with ChooseLevel / ClearGrade / SetAxesSwapped and the student commands; the phone-only Level and
 * Calculation sheets are never rendered here (the Stateful screen closes them on widening, OQ-5). No animations and no
 * BoxWithConstraints (desktop resize rules); the scroll states live in this branch only.
 */
@Composable
internal fun GradeStudentDesktopContent(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    onBack: () -> Unit,
    onExport: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { GradingDesktopHeader(uiState = uiState, onCommand = onCommand, onBack = onBack, onExport = onExport) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            val grid = uiState.grid
            val result = uiState.result
            when {
                uiState.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                uiState.showsGrading && grid != null && result != null ->
                    GradingBody(grid, result, uiState.levelGoneNote, onCommand)
                else -> GradingStateMessage(uiState, Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
private fun GradingBody(
    grid: GradingGrid,
    result: GradingResultSummary,
    levelGoneNote: GradingLevelGoneNote?,
    onCommand: (GradeStudentCommand) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (grid.isManyColumns) ManyColumnsHint(grid)
            GradingGridTable(grid = grid, onCommand = onCommand, modifier = Modifier.fillMaxWidth())
            levelGoneNote?.let { GradingLevelGoneNoteText(it) }
        }
        GradingCalculationTable(result)
        GradingResultBlock(result)
    }
}

@Composable
private fun GradeStudentDesktopPreview(darkTheme: Boolean, uiState: GradeStudentUIState) = AppTheme(darkTheme = darkTheme) {
    GradeStudentDesktopContent(
        uiState = uiState,
        onCommand = {},
        onBack = {},
        onExport = {},
        snackbarHostState = remember { SnackbarHostState() },
    )
}

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradeStudentDesktopAnnaPreview() = GradeStudentDesktopPreview(darkTheme = false, uiState = GradingDesktopPreviewData.anna)

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradeStudentDesktopAnnaSwappedPreview() = GradeStudentDesktopPreview(
    darkTheme = false,
    uiState = GradingDesktopPreviewData.annaSwapped,
)

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradeStudentDesktopKmkPreview() = GradeStudentDesktopPreview(darkTheme = false, uiState = GradingDesktopPreviewData.annaKmk)

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradeStudentDesktopKmkSwappedPreview() =
    GradeStudentDesktopPreview(darkTheme = false, uiState = GradingDesktopPreviewData.annaKmkSwapped)

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradeStudentDesktopAnnaDarkPreview() = GradeStudentDesktopPreview(darkTheme = true, uiState = GradingDesktopPreviewData.anna)

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradeStudentDesktopLenaPreview() = GradeStudentDesktopPreview(darkTheme = false, uiState = GradingDesktopPreviewData.lena)

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradeStudentDesktopPaulPreview() = GradeStudentDesktopPreview(darkTheme = false, uiState = GradingDesktopPreviewData.paul)

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradeStudentDesktopLevelGonePreview() =
    GradeStudentDesktopPreview(darkTheme = false, uiState = GradingPreviewData.levelGone)

@Preview(widthDp = 1440, heightDp = 1040)
@Composable
private fun GradeStudentDesktopLevelGoneDarkPreview() =
    GradeStudentDesktopPreview(darkTheme = true, uiState = GradingPreviewData.levelGone)

@Preview(widthDp = 1000, heightDp = 900)
@Composable
private fun GradeStudentDesktopNarrowPreview() = GradeStudentDesktopPreview(darkTheme = false, uiState = GradingDesktopPreviewData.anna)

@Preview(widthDp = 1440, heightDp = 600)
@Composable
private fun GradeStudentDesktopLoadingPreview() = GradeStudentDesktopPreview(darkTheme = false, uiState = GradeStudentUIState.Loading)

@Preview(widthDp = 1440, heightDp = 600)
@Composable
private fun GradeStudentDesktopMissingPreview() =
    GradeStudentDesktopPreview(darkTheme = true, uiState = GradeStudentUIState(isLoading = false, isMissing = true))

@Preview(widthDp = 1440, heightDp = 600)
@Composable
private fun GradeStudentDesktopUnavailablePreview() = GradeStudentDesktopPreview(
    darkTheme = false,
    uiState = GradingPreviewData.unavailable,
)

@Preview(widthDp = 1440, heightDp = 600)
@Composable
private fun GradeStudentDesktopUnknownStudentPreview() =
    GradeStudentDesktopPreview(darkTheme = true, uiState = GradingPreviewData.studentMissing)

@Preview(widthDp = 1440, heightDp = 600)
@Composable
private fun GradeStudentDesktopNoCriteriaPreview() = GradeStudentDesktopPreview(darkTheme = false, uiState = GradingPreviewData.noCriteria)
