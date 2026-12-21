package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_percent_value
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_total_100
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightCriterionItem
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.cappedFontScaleFactor
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Beyond this the serif "100%" no longer fits the fixed donut hole (compose-ui-previews §2.6). */
private const val READOUT_MAX_FONT_SCALE = 1.3f

/**
 * Focused criterion name + serif percentage (+ "Total 100%" on desktop) inside the fixed donut hole. The effective
 * font scale is capped at [READOUT_MAX_FONT_SCALE] like the evaluation title: the hole cannot grow, and the focused
 * criterion's name and weight are repeated, uncapped, in its row below, so nothing is lost at 200 %.
 */
@Composable
internal fun WeightsDonutCenterReadout(
    focusedItem: WeightCriterionItem?,
    nameMissingLabel: String,
    metrics: WeightsDonutMetrics,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val sizeFactor = cappedFontScaleFactor(READOUT_MAX_FONT_SCALE)
    Column(
        modifier = modifier.widthIn(max = metrics.centerReadoutMaxWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val label = focusedItem?.name?.trim()?.ifEmpty { nameMissingLabel } ?: "-"
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.scaledBy(sizeFactor),
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (focusedItem != null) {
            Text(
                text = stringResource(Res.string.rubric_weights_percent_value, focusedItem.weightPercent),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = FontFamily.Serif,
                    fontSize = metrics.percentFontSize * sizeFactor,
                    lineHeight = metrics.percentLineHeight * sizeFactor,
                    fontWeight = FontWeight.Normal,
                ),
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        if (metrics.showTotalLabel) {
            Text(
                text = stringResource(Res.string.rubric_weights_total_100),
                style = MaterialTheme.typography.labelMedium.scaledBy(sizeFactor),
                color = colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

private fun TextStyle.scaledBy(factor: Float): TextStyle = copy(fontSize = fontSize * factor, lineHeight = lineHeight * factor)

@Composable
private fun WeightsDonutCenterReadoutPreview(layout: CriteriaTreeLayout) = AppTheme {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsDonutCenterReadout(
            focusedItem = WeightCriterionItem(
                id = "sole",
                name = "Sentence structure",
                weightPercent = 100,
                weightFraction = 1.0,
                fieldText = "100",
                isLocked = false,
                canChange = false,
                isSoleUnlocked = true,
                showSoleUnlockedNote = false,
                canToggleLock = false,
                maxAllowedPercent = 100,
                lockedOthersPercent = 0,
                isFocused = true,
                feedback = null,
            ),
            nameMissingLabel = "Name missing",
            metrics = donutMetricsFor(layout),
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(fontScale = 2f)
@Composable
private fun WeightsDonutCenterReadoutPhoneHugeFontPreview() = WeightsDonutCenterReadoutPreview(CriteriaTreeLayout.Phone)

@Preview(fontScale = 2f)
@Composable
private fun WeightsDonutCenterReadoutDesktopHugeFontPreview() = WeightsDonutCenterReadoutPreview(CriteriaTreeLayout.Desktop)
