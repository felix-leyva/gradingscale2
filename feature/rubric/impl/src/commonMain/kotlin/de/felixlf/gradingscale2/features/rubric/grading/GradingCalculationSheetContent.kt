package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_calculation_final
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_calculation_provisional
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_calculation_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_column_criterion
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_column_points
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_column_weight
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_grade_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_grade_label_named
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_value
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_not_graded
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_points
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_provisional_note
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_weight_times
import de.felixlf.gradingscale2.core.ui.resources.rubric_student_status_graded
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingCalculationRow
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResultSummary
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

private val VALUE_COLUMN_WIDTH = 56.dp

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
        ColumnLabels()
        result.rows.forEach { CalculationRow(it) }
        FinalBox(result)
        if (!result.isFinal) {
            Text(
                text = stringResource(Res.string.rubric_grading_provisional_note),
                style = smallStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
            )
        }
    }
}

@Composable
private fun ColumnLabels() {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.rubric_grading_column_criterion),
            style = resultLabelStyle(),
            color = color,
            modifier = Modifier.weight(1f),
        )
        ValueText(stringResource(Res.string.rubric_grading_column_weight), resultLabelStyle(), color)
        ValueText(stringResource(Res.string.rubric_grading_column_points), resultLabelStyle(), color)
    }
}

@Composable
private fun CalculationRow(row: GradingCalculationRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.rubricColors.raisedCard)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(nameOrMissing(row.name), style = bodyStyle(), color = MaterialTheme.colorScheme.onSurface)
            Text(rowResultText(row), style = smallStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ValueText(
            text = stringResource(Res.string.rubric_grading_weight_times, row.weightText),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ValueText(
            text = row.pointsText?.let { stringResource(Res.string.rubric_grading_points, it) }
                ?: stringResource(Res.string.rubric_grading_no_value),
            style = bodyStyle().merge(TextStyle(fontWeight = FontWeight.Medium)),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun FinalBox(result: GradingResultSummary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = MaterialTheme.colorScheme.onPrimaryContainer
        Column(modifier = Modifier.weight(1f)) {
            Text(resultLabel(result.isFinal), style = resultLabelStyle(), color = color)
            Text(resultPercentText(result.percentText), style = resultPercentStyle(), color = color)
        }
        Column(horizontalAlignment = Alignment.End) {
            val label = result.gradeName?.takeIf { result.showsFullGradeName }
                ?.let { stringResource(Res.string.rubric_grading_grade_label_named, it) }
                ?: stringResource(Res.string.rubric_grading_grade_label)
            Text(label, style = smallStyle(), color = color)
            Text(
                text = result.gradeBadgeText ?: stringResource(Res.string.rubric_grading_no_value),
                style = bigGradeStyle(),
                color = color,
                maxLines = 1,
            )
        }
    }
}

/** "Grade 2 · 90%", "1 of 3 graded" or "Not graded yet". */
@Composable
private fun rowResultText(row: GradingCalculationRow): String {
    val subtotal = row.subtotalPercentText
    return when {
        subtotal != null -> gradingSubtotalText(row.subtotalGradeName, subtotal)
        row.gradedCount > 0 -> stringResource(Res.string.rubric_student_status_graded, row.gradedCount, row.totalCount)
        else -> stringResource(Res.string.rubric_grading_not_graded)
    }
}

@Composable
private fun ValueText(text: String, style: TextStyle, color: Color) {
    Text(text = text, style = style, color = color, textAlign = TextAlign.End, modifier = Modifier.widthIn(min = VALUE_COLUMN_WIDTH))
}

@Composable
private fun bodyStyle(): TextStyle = MaterialTheme.typography.bodyLarge.merge(TextStyle(fontSize = 16.sp, lineHeight = 24.sp))

@Composable
private fun smallStyle(): TextStyle = MaterialTheme.typography.bodySmall.merge(TextStyle(fontSize = 12.sp, lineHeight = 16.sp))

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
