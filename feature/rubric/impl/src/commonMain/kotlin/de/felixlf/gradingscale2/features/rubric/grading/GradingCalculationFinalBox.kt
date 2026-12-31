package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_grade_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_grade_label_named
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_value
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResultSummary
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize
import org.jetbrains.compose.resources.stringResource

/** Below this "FINAL RESULT" and the 22 sp percent would break mid-word; scaled with the font like the text. */
private val LABEL_MIN_WIDTH = 140.dp

/**
 * The calculation sheet's final box on primaryContainer: label + percent, then the grade label and the 45 sp serif
 * grade. A FlowRow like the desktop GradingResultBlock: at 320 dp × 200 % the grade column wraps right-aligned under
 * the percent instead of squeezing it.
 */
@Composable
internal fun CalculationFinalBox(result: GradingResultSummary, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onPrimaryContainer
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).widthIn(min = fontScaledSize(LABEL_MIN_WIDTH))) {
            Text(resultLabel(result.isFinal), style = resultLabelStyle(), color = color)
            Text(resultPercentText(result.calculationPercentText), style = resultPercentStyle(), color = color)
        }
        Column(horizontalAlignment = Alignment.End) {
            val label = result.gradeName?.takeIf { result.showsFullGradeName }
                ?.let { stringResource(Res.string.rubric_grading_grade_label_named, it) }
                ?: stringResource(Res.string.rubric_grading_grade_label)
            Text(label, style = calculationSmallStyle(), color = color)
            Text(
                text = result.gradeBadgeText ?: stringResource(Res.string.rubric_grading_no_value),
                style = bigGradeStyle(),
                color = color,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CalculationFinalBoxPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(8.dp)) {
            listOf(GradingPreviewData.anna, GradingPreviewData.lena, GradingPreviewData.annaKmk)
                .mapNotNull { it.result }
                .forEach { CalculationFinalBox(it) }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun CalculationFinalBoxLightPreview() = CalculationFinalBoxPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun CalculationFinalBoxDarkPreview() = CalculationFinalBoxPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun CalculationFinalBoxHugeFontPreview() = CalculationFinalBoxPreview(darkTheme = false)
