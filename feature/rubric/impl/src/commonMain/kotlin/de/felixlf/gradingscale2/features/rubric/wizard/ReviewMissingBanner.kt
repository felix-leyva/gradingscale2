package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_all_written
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_fill_in
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_missing_title
import de.felixlf.gradingscale2.entities.features.rubric.wizard.MissingDescriptorsSummary
import de.felixlf.gradingscale2.entities.features.rubric.wizard.MissingDescriptorsSummaryBuilder
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.state
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val BANNER_SHAPE = RoundedCornerShape(12.dp)

/**
 * warningContainer (the design's amber tertiary-container) "n descriptors are still empty" + detail + underlined "Fill in"; primaryContainer "All n descriptors
 * written." when nothing is missing; nothing when there are no cells at all (no criteria or levels).
 */
@Composable
internal fun ReviewMissingBanner(
    summary: MissingDescriptorsSummary,
    descriptorTotal: Int,
    onFillIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        summary.totalEmpty > 0 -> MissingBanner(summary = summary, onFillIn = onFillIn, modifier = modifier)
        descriptorTotal > 0 -> AllWrittenBanner(total = descriptorTotal, modifier = modifier)
    }
}

@Composable
private fun MissingBanner(summary: MissingDescriptorsSummary, onFillIn: () -> Unit, modifier: Modifier) {
    val contentColor = MaterialTheme.rubricColors.onWarningContainer
    Surface(modifier = modifier.fillMaxWidth(), shape = BANNER_SHAPE, color = MaterialTheme.rubricColors.warningContainer) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = pluralStringResource(Res.plurals.rubric_wizard_review_missing_title, summary.totalEmpty, summary.totalEmpty),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = contentColor,
                )
                Text(text = missingDescriptorsDetail(summary), style = MaterialTheme.typography.bodySmall, color = contentColor)
            }
            TextButton(onClick = onFillIn, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    text = stringResource(Res.string.rubric_wizard_review_fill_in),
                    style = MaterialTheme.typography.labelLarge,
                    textDecoration = TextDecoration.Underline,
                    color = contentColor,
                )
            }
        }
    }
}

@Composable
private fun AllWrittenBanner(total: Int, modifier: Modifier) {
    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    Surface(modifier = modifier.fillMaxWidth(), shape = BANNER_SHAPE, color = MaterialTheme.colorScheme.primaryContainer) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            Text(
                text = pluralStringResource(Res.plurals.rubric_wizard_review_all_written, total, total),
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun ReviewMissingBannerPreview(darkTheme: Boolean, allWritten: Boolean) = AppTheme(darkTheme = darkTheme) {
    val uiState = state(WizardStep.Review, allDescriptorsWritten = allWritten)
    Surface(color = MaterialTheme.colorScheme.background) {
        ReviewMissingBanner(
            summary = MissingDescriptorsSummaryBuilder.build(uiState.emptyDescriptorCells, uiState.criteria, uiState.levels),
            descriptorTotal = uiState.descriptorTotal,
            onFillIn = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun ReviewMissingBannerLightPreview() = ReviewMissingBannerPreview(darkTheme = false, allWritten = false)

@Preview(widthDp = 390)
@Composable
private fun ReviewMissingBannerDarkPreview() = ReviewMissingBannerPreview(darkTheme = true, allWritten = false)

@Preview(widthDp = 390)
@Composable
private fun ReviewMissingBannerAllWrittenPreview() = ReviewMissingBannerPreview(darkTheme = false, allWritten = true)

@Preview(widthDp = 320, fontScale = 1.3f)
@Composable
private fun ReviewMissingBannerLargeFontPreview() = ReviewMissingBannerPreview(darkTheme = false, allWritten = false)
