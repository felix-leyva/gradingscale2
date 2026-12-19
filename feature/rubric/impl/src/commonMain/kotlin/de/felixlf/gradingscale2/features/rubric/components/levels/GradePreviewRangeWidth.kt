package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val RANGE_MIN_WIDTH = 72.dp

/**
 * Width of the preview's RANGE column: the widest range (body text) or [header] (in [headerStyle]) on one line, at
 * least 72 dp, so "100–100%" never wraps and every row shares the same column.
 */
@Composable
internal fun rememberRangeColumnWidth(rangeTexts: List<String>, header: String, headerStyle: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val bodyStyle = MaterialTheme.typography.bodyMedium
    val density = LocalDensity.current
    return remember(rangeTexts, header, bodyStyle, headerStyle, density) {
        val rangeWidths = rangeTexts.map { measurer.measure(it, bodyStyle, softWrap = false).size.width }
        val headerWidth = measurer.measure(header, headerStyle, softWrap = false).size.width
        maxOf(RANGE_MIN_WIDTH, with(density) { (rangeWidths + headerWidth).max().toDp() })
    }
}
