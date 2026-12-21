package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_value
import de.felixlf.gradingscale2.core.ui.resources.rubric_student_status_graded
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResultSummary
import de.felixlf.gradingscale2.features.rubric.grading.resultLabel
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/**
 * The header's result pill (board `role=status`, not clickable: the calculation is below the grid): "FINAL RESULT
 * 87.7%" on primaryContainer, else "PROVISIONAL 3 of 6 graded" on surfaceContainer, and the grade in a white circle
 * ("–" before any grade). One content description like the board's aria label; a polite live region so a screen
 * reader hears the new result after each grade. Heights are minimums: two sp text lines outgrow 44 dp from ≈ 130 %.
 */
@Composable
internal fun GradingResultChip(result: GradingResultSummary, modifier: Modifier = Modifier) {
    val container = if (result.isFinal) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
    val content = if (result.isFinal) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    val description = resultChipDescription(result)
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(container)
            .clearAndSetSemantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            }
            .padding(start = 14.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(resultLabel(result.isFinal), style = desktopLabelStyle(size = 11, lineHeight = 14), color = content)
            Text(
                text = if (result.isFinal) percentOrDash(result.percentText) else progressText(result),
                style = desktopTextStyle(13, 16).merge(TextStyle(fontFeatureSettings = "tnum")),
                color = content,
            )
        }
        GradeCircle(result.gradeBadgeText ?: stringResource(Res.string.rubric_grading_no_value))
    }
}

@Composable
private fun progressText(result: GradingResultSummary): String =
    stringResource(Res.string.rubric_student_status_graded, result.gradedCount, result.totalCount)

@Composable
private fun GradeCircle(text: String) {
    Box(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .widthIn(min = 34.dp)
            .clip(CircleShape)
            .background(MaterialTheme.rubricColors.raisedCard)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = desktopSerifStyle(20, 24).merge(TextStyle(fontWeight = FontWeight.Normal)),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun GradingResultChipsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                GradingDesktopPreviewData.anna,
                GradingDesktopPreviewData.annaKmk,
                GradingDesktopPreviewData.lena,
                GradingDesktopPreviewData.paul,
            )
                .mapNotNull { it.result }
                .forEach { GradingResultChip(result = it) }
        }
    }
}

@Preview
@Composable
private fun GradingResultChipLightPreview() = GradingResultChipsPreview(darkTheme = false)

@Preview
@Composable
private fun GradingResultChipDarkPreview() = GradingResultChipsPreview(darkTheme = true)

@Preview(fontScale = 1.3f)
@Composable
private fun GradingResultChipLargeFontPreview() = GradingResultChipsPreview(darkTheme = false)

@Preview(fontScale = 2f)
@Composable
private fun GradingResultChipHugeFontPreview() = GradingResultChipsPreview(darkTheme = false)
