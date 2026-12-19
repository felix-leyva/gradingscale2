package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.entities.features.rubric.wizard.ReviewSummary
import de.felixlf.gradingscale2.entities.features.rubric.wizard.ReviewSummaryBuilder
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsPreviewData
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.oralExamCriteria
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/** Name (or "Name missing" in error colour), subject · scale, structure and levels lines (wizard Review, overview). */
@Composable
internal fun ReviewSummaryCard(
    summary: ReviewSummary,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.rubricColors.raisedCard,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (summary.isNameMissing) stringResource(Res.string.rubric_criteria_name_missing) else summary.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (summary.isNameMissing) colorScheme.error else colorScheme.onSurface,
            )
            listOf(reviewSubjectLine(summary), reviewStructureLine(summary), reviewLevelsLine(summary)).forEach { line ->
                Text(text = line, style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ReviewSummaryCardPreview(darkTheme: Boolean, summary: ReviewSummary) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        ReviewSummaryCard(summary = summary, modifier = Modifier.padding(16.dp))
    }
}

private val gradeSummary = ReviewSummaryBuilder.build(
    name = "Oral exam, year 9",
    subject = "Spanish",
    scaleName = LevelsPreviewData.grundschule.gradeScaleName,
    criteria = oralExamCriteria,
    levels = Levels.forGradeScale(LevelsPreviewData.grundschule),
    isGradeMode = true,
)

private val customSummary = ReviewSummaryBuilder.build(
    name = "",
    subject = null,
    scaleName = LevelsPreviewData.kmk.gradeScaleName,
    criteria = oralExamCriteria,
    levels = Levels.forCustomLevels(LevelsPreviewData.customDraft(80, 60, 40, 0).customLevels!!),
    isGradeMode = false,
)

@Preview(widthDp = 390)
@Composable
private fun ReviewSummaryCardGradeLightPreview() = ReviewSummaryCardPreview(darkTheme = false, summary = gradeSummary)

@Preview(widthDp = 390)
@Composable
private fun ReviewSummaryCardCustomDarkPreview() = ReviewSummaryCardPreview(darkTheme = true, summary = customSummary)

@Preview(widthDp = 320, fontScale = 1.3f)
@Composable
private fun ReviewSummaryCardLargeFontPreview() = ReviewSummaryCardPreview(darkTheme = false, summary = customSummary)
