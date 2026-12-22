package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_calculation_final
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_calculation_provisional
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_calculation_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_provisional_note
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.stringResource

/**
 * Body of the calculation sheet (board lines 171–215): one row per main criterion (result line, "× 30%", "= 27"), the
 * final box, and the provisional note while not every leaf is graded. Points appear only for complete mains.
 */
@Composable
internal fun GradingCalculationSheetContent(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val result = uiState.result ?: return
    val studentName = nameOrMissing(uiState.studentName.orEmpty())
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        GradingSheetHeader(
            title = stringResource(Res.string.rubric_grading_calculation_title),
            meta = stringResource(
                if (result.isFinal) Res.string.rubric_grading_calculation_final else Res.string.rubric_grading_calculation_provisional,
                studentName,
            ),
            onClose = { onCommand(GradeStudentCommand.CloseSheet) },
        )
        CalculationColumnLabels()
        result.rows.forEach { CalculationRow(it) }
        CalculationFinalBox(result)
        if (!result.isFinal) {
            Text(
                text = stringResource(Res.string.rubric_grading_provisional_note),
                style = calculationSmallStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
            )
        }
    }
}

@Composable
private fun GradingCalculationSheetPreview(darkTheme: Boolean, uiState: GradeStudentUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        GradingCalculationSheetContent(uiState = uiState, onCommand = {})
    }
}

@Preview(widthDp = 390, heightDp = 520)
@Composable
private fun GradingCalculationSheetFinalPreview() = GradingCalculationSheetPreview(darkTheme = false, uiState = GradingPreviewData.anna)

@Preview(widthDp = 390, heightDp = 520)
@Composable
private fun GradingCalculationSheetProvisionalDarkPreview() =
    GradingCalculationSheetPreview(darkTheme = true, uiState = GradingPreviewData.lena)

@Preview(widthDp = 360, heightDp = 640, fontScale = 1.3f)
@Composable
private fun GradingCalculationSheetKmkLargeFontPreview() =
    GradingCalculationSheetPreview(darkTheme = false, uiState = GradingPreviewData.annaKmk)

@Preview(widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun GradingCalculationSheetHugeFontPreview() =
    GradingCalculationSheetPreview(darkTheme = false, uiState = GradingPreviewData.lena)
