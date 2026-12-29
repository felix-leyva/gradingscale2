package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_criteria_graded
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_weighted_result
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_grade_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_grade_label_named
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_value
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResultSummary
import de.felixlf.gradingscale2.features.rubric.grading.resultLabel
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val BLOCK_SHAPE = RoundedCornerShape(16.dp)

/**
 * The result block at the bottom (board lines 162–175) on primaryContainer: "FINAL RESULT" / "PROVISIONAL" with
 * "6 of 6 criteria graded", the weighted result, and the grade in serif 57/64 ("Grade · 14 (1)" when the badge does
 * not say it all). Wraps on narrow windows like the board's flex-wrap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GradingResultBlock(result: GradingResultSummary, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onPrimaryContainer
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .clip(BLOCK_SHAPE)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).widthIn(min = 220.dp)) {
            Text(resultLabel(result.isFinal), style = desktopLabelStyle(), color = color)
            Text(
                text = pluralStringResource(
                    Res.plurals.rubric_grading_desktop_criteria_graded,
                    result.totalCount,
                    result.gradedCount,
                    result.totalCount,
                ),
                style = desktopTextStyle(14, 20),
                color = color,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(stringResource(Res.string.rubric_grading_desktop_weighted_result), style = desktopTextStyle(12, 16), color = color)
            Text(percentOrDash(result.percentText), style = desktopTextStyle(28, 36), color = color)
        }
        Column(modifier = Modifier.widthIn(min = 120.dp), horizontalAlignment = Alignment.End) {
            val label = result.gradeName?.takeIf { result.showsFullGradeName }
                ?.let { stringResource(Res.string.rubric_grading_grade_label_named, it) }
                ?: stringResource(Res.string.rubric_grading_grade_label)
            Text(label, style = desktopTextStyle(12, 16), color = color)
            Text(
                text = result.gradeBadgeText ?: stringResource(Res.string.rubric_grading_no_value),
                style = desktopSerifStyle(57, 64),
                color = color,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GradingResultBlocksPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        listOf(
            GradingDesktopPreviewData.anna,
            GradingDesktopPreviewData.lena,
            GradingDesktopPreviewData.annaKmk,
            GradingDesktopPreviewData.paul,
        )
            .mapNotNull { it.result }
            .forEach { GradingResultBlock(result = it) }
    }
}

@Preview(widthDp = 1100)
@Composable
private fun GradingResultBlockLightPreview() = GradingResultBlocksPreview(darkTheme = false)

@Preview(widthDp = 1100)
@Composable
private fun GradingResultBlockDarkPreview() = GradingResultBlocksPreview(darkTheme = true)

@Preview(widthDp = 700, fontScale = 1.3f)
@Composable
private fun GradingResultBlockLargeFontPreview() = GradingResultBlocksPreview(darkTheme = false)
