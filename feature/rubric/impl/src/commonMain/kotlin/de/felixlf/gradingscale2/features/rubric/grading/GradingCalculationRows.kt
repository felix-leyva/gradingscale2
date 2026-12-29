package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_column_criterion
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_column_points
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_column_weight
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_value
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_points
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_weight_times
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingCalculationRow
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

/** Spec §11 / §7.4: the criterion name never gets narrower than this; the values wrap under it instead. */
private val NAME_MIN_WIDTH = 140.dp

/**
 * "CRITERION · WEIGHT · POINTS" above the rows, wrapping exactly like them (OQ-5 A: values carry units): when a row's
 * values move under the name, "WEIGHT · POINTS" moves under "CRITERION", right-aligned, instead of breaking it.
 */
@Composable
internal fun CalculationColumnLabels(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
    ) {
        Text(
            text = stringResource(Res.string.rubric_grading_column_criterion),
            style = resultLabelStyle(),
            color = color,
            modifier = Modifier.weight(1f).widthIn(min = fontScaledSize(NAME_MIN_WIDTH)),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CalculationValueText(stringResource(Res.string.rubric_grading_column_weight), resultLabelStyle(), color)
            CalculationValueText(stringResource(Res.string.rubric_grading_column_points), resultLabelStyle(), color)
        }
    }
}

/**
 * One main criterion: name + result line, then "× 30%" and "= 27 pts". A FlowRow (spec §11 "calculation rows"): when
 * the name would drop below [NAME_MIN_WIDTH] (scaled with the font), weight and points move under it, right-aligned.
 */
@Composable
internal fun CalculationRow(row: GradingCalculationRow, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.rubricColors.raisedCard)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).widthIn(min = fontScaledSize(NAME_MIN_WIDTH))) {
            Text(nameOrMissing(row.name), style = calculationBodyStyle(), color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = gradingMainResultText(
                    gradedCount = row.gradedCount,
                    totalCount = row.totalCount,
                    damagedCount = row.damagedCount,
                    levelGoneCount = row.levelGoneCount,
                    gradeName = row.subtotalGradeName,
                    percentText = row.subtotalPercentText,
                ),
                style = calculationSmallStyle(),
                color = if (row.damagedCount > 0 || row.levelGoneCount > 0) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        CalculationValues(row)
    }
}

@Composable
private fun CalculationValues(row: GradingCalculationRow) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CalculationValueText(
            text = stringResource(Res.string.rubric_grading_weight_times, row.weightText.localizedDecimals()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CalculationValueText(
            text = row.pointsText?.let { stringResource(Res.string.rubric_grading_points, it.localizedDecimals()) }
                ?: stringResource(Res.string.rubric_grading_no_value),
            style = calculationBodyStyle().merge(TextStyle(fontWeight = FontWeight.Medium)),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun CalculationRowsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CalculationColumnLabels()
            GradingPreviewData.lena.result?.rows?.forEach { CalculationRow(it) }
            GradingPreviewData.damaged.result?.rows?.filter { it.damagedCount > 0 }?.forEach { CalculationRow(it) }
            GradingPreviewData.levelGone.result?.rows?.filter { it.levelGoneCount > 0 }?.forEach { CalculationRow(it) }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun CalculationRowsLightPreview() = CalculationRowsPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun CalculationRowsDarkPreview() = CalculationRowsPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun CalculationRowsHugeFontPreview() = CalculationRowsPreview(darkTheme = false)
