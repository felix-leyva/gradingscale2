package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_total_100
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val PHONE_CENTER_NAME_MAX_WIDTH = 100.dp
private val DESKTOP_CENTER_NAME_MAX_WIDTH = 120.dp

/**
 * Centre readout showing the focused criterion name and percentage (plus `"Total 100%"` on desktop).
 * A polite live region announces focused-weight updates to screen readers.
 */
@Composable
internal fun WeightsDonutCenterLabel(
    name: String,
    percent: Int,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
) {
    val nameMaxWidth = if (isCompact) PHONE_CENTER_NAME_MAX_WIDTH else DESKTOP_CENTER_NAME_MAX_WIDTH
    val percentBaseStyle = if (isCompact) {
        MaterialTheme.typography.headlineLarge
    } else {
        MaterialTheme.typography.displaySmall
    }
    Column(
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = weightsEditorDisplayName(name),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = nameMaxWidth),
        )
        Text(
            text = weightsEditorPercentText(percent),
            style = percentBaseStyle.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        if (!isCompact) {
            Text(
                text = stringResource(Res.string.rubric_weights_total_100),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

@Preview(name = "Center Label Phone Light")
@Composable
private fun WeightsDonutCenterLabelPhoneLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsDonutCenterLabel(name = "Grammar", percent = 50, isCompact = true)
    }
}

@Preview(name = "Center Label Desktop Dark")
@Composable
private fun WeightsDonutCenterLabelDesktopDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsDonutCenterLabel(name = "Sentence structure", percent = 25, isCompact = false)
    }
}
