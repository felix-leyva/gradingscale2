package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_weight_percent
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_column_points
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_column_weight
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_calculation
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_result
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_total
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_total_points
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_value
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_points
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_weight_times
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingCalculationRow
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResultSummary
import de.felixlf.gradingscale2.features.rubric.grading.GradingPreviewData
import de.felixlf.gradingscale2.features.rubric.grading.gradingMainResultText
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

private val FRAME_SHAPE = RoundedCornerShape(12.dp)
private val NAME_MIN_WIDTH = 140.dp

// In sp so the value columns grow with the font scale ("= 87.7%" stays on one line at 1.3×).
private val RESULT_WIDTH = 170.sp
private val VALUE_WIDTH = 90.sp

/**
 * The calculation below the grid (board lines 137–160): one row per main ("Grade 2 · 90%", "× 30%", "= 27") and the
 * Total row ("100%", "= 87.7%" in primary only when final). Same summary as the phone's bar and sheet (#22).
 */
@Composable
internal fun GradingCalculationTable(result: GradingResultSummary, modifier: Modifier = Modifier) {
    val divider = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(FRAME_SHAPE)
            .background(MaterialTheme.rubricColors.raisedCard)
            .border(width = 1.dp, color = divider, shape = FRAME_SHAPE)
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        ColumnLabels()
        result.rows.forEach { row ->
            HorizontalDivider(thickness = 1.dp, color = divider)
            CriterionRow(row)
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onSurface)
        TotalRow(result)
    }
}

@Composable
private fun ColumnLabels() {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    TableRow(modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)) {
        Text(
            stringResource(Res.string.rubric_grading_desktop_calculation),
            style = desktopLabelStyle(),
            color = color,
            modifier = nameCell(),
        )
        ValueCell(stringResource(Res.string.rubric_grading_desktop_result), RESULT_WIDTH, desktopLabelStyle(), color)
        ValueCell(stringResource(Res.string.rubric_grading_column_weight), VALUE_WIDTH, desktopLabelStyle(), color)
        ValueCell(stringResource(Res.string.rubric_grading_column_points), VALUE_WIDTH, desktopLabelStyle(), color)
    }
}

@Composable
private fun CriterionRow(row: GradingCalculationRow) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    TableRow(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(nameOrMissing(row.name), style = desktopTextStyle(16, 24), color = MaterialTheme.colorScheme.onSurface, modifier = nameCell())
        ValueCell(
            text = gradingMainResultText(
                gradedCount = row.gradedCount,
                totalCount = row.totalCount,
                damagedCount = row.damagedCount,
                levelGoneCount = row.levelGoneCount,
                gradeName = row.subtotalGradeName,
                percentText = row.subtotalPercentText,
            ),
            width = RESULT_WIDTH,
            style = desktopTextStyle(14, 20),
            color = if (row.damagedCount > 0 || row.levelGoneCount > 0) MaterialTheme.colorScheme.error else secondary,
        )
        ValueCell(
            stringResource(Res.string.rubric_grading_weight_times, row.weightText.localizedDecimals()),
            VALUE_WIDTH,
            desktopTextStyle(14, 20),
            secondary,
        )
        ValueCell(
            text = row.pointsText?.let { stringResource(Res.string.rubric_grading_points, it.localizedDecimals()) }
                ?: stringResource(Res.string.rubric_grading_no_value),
            width = VALUE_WIDTH,
            style = desktopTextStyle(16, 24, FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun TotalRow(result: GradingResultSummary) {
    val percent = result.calculationPercentText?.takeIf { result.isFinal }
    TableRow(modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)) {
        Text(
            text = stringResource(Res.string.rubric_grading_desktop_total),
            style = desktopTextStyle(16, 24, FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = nameCell(),
        )
        ValueCell("", RESULT_WIDTH, desktopTextStyle(14, 20), MaterialTheme.colorScheme.onSurfaceVariant)
        ValueCell(
            text = stringResource(Res.string.rubric_criteria_weight_percent, result.totalWeightText.localizedDecimals()),
            width = VALUE_WIDTH,
            style = desktopTextStyle(14, 20),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ValueCell(
            text = percent?.let { stringResource(Res.string.rubric_grading_desktop_total_points, it.localizedDecimals()) }
                ?: stringResource(Res.string.rubric_grading_no_value),
            width = VALUE_WIDTH,
            style = desktopTextStyle(16, 24, FontWeight.Medium),
            color = if (percent != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun TableRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

private fun RowScope.nameCell(): Modifier = Modifier.weight(1f).widthIn(min = NAME_MIN_WIDTH).alignByBaseline()

@Composable
private fun RowScope.ValueCell(text: String, width: TextUnit, style: TextStyle, color: Color) {
    val cellWidth = with(LocalDensity.current) { width.toDp() }
    Text(text = text, style = style, color = color, textAlign = TextAlign.End, modifier = Modifier.width(cellWidth).alignByBaseline())
}

@Composable
private fun GradingCalculationTablesPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        listOf(
            GradingDesktopPreviewData.anna,
            GradingDesktopPreviewData.lena,
            GradingDesktopPreviewData.annaKmk,
            GradingDesktopPreviewData.paul,
            GradingDesktopPreviewData.damaged,
            GradingPreviewData.levelGone,
        )
            .mapNotNull { it.result }
            .forEach { GradingCalculationTable(result = it) }
    }
}

@Preview(widthDp = 1100)
@Composable
private fun GradingCalculationTableLightPreview() = GradingCalculationTablesPreview(darkTheme = false)

@Preview(widthDp = 1100)
@Composable
private fun GradingCalculationTableDarkPreview() = GradingCalculationTablesPreview(darkTheme = true)

@Preview(widthDp = 900, fontScale = 1.3f)
@Composable
private fun GradingCalculationTableLargeFontPreview() = GradingCalculationTablesPreview(darkTheme = false)
