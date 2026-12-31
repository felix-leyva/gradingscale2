package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_total_weight
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

private val MIN_WEIGHT_FONT_SIZE = 8.sp

/**
 * The title of the result card and the total weight. The weight takes a line of its own where the two do not fit, so that
 * it does not take the width of the title.
 *
 * @param totalWeight null while there are no partial grades.
 */
@Composable
internal fun WeightedSummaryHeader(title: String, totalWeight: String?, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (totalWeight != null) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Text(
                    text = stringResource(Res.string.weighted_calculator_total_weight, totalWeight.localizedDecimals()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    // A long word such as "Gesamtgewichtung:" gets a smaller font instead of being broken.
                    autoSize = BadgeTextAutoSize(MIN_WEIGHT_FONT_SIZE, MaterialTheme.typography.labelSmall.fontSize),
                )
            }
        }
    }
}

@Preview(widthDp = 280)
@Preview(widthDp = 280, fontScale = 2f)
@Composable
private fun WeightedSummaryHeaderPreview() = AppTheme {
    Surface {
        WeightedSummaryHeader(title = "Standard High School (1-6)", totalWeight = "40.25")
    }
}
