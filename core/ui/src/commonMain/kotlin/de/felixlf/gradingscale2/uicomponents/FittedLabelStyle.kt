package de.felixlf.gradingscale2.uicomponents

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * [style] at the size [selectedLabelFontSize] picks for [label] in [maxWidth], or null when no size down to the
 * unscaled one fits (no label). The floor is [unscaledSize], the theme size in dp, converted back to sp in this density:
 * dividing by fontScale would be wrong where font scaling is non-linear (Android 14+). A caller that has already made
 * the size of [style] smaller, to cap its growth, passes the theme size itself.
 */
@Composable
fun fittedLabelStyle(label: String, style: TextStyle, maxWidth: Dp, unscaledSize: Dp = style.fontSize.value.dp): TextStyle? {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(label, style, maxWidth, unscaledSize, density) {
        val maxWidthPx = with(density) { maxWidth.roundToPx() }
        val floorSp = with(density) { unscaledSize.toSp() }.value
        val words = label.split(' ').filter { it.isNotEmpty() }
        val sizeSp = selectedLabelFontSize(scaledSp = style.fontSize.value, floorSp = floorSp, maxWidthPx = maxWidthPx) { sizeSp ->
            val sized = style.atSize(sizeSp)
            words.maxOfOrNull { word -> measurer.measure(word, sized, softWrap = false, maxLines = 1).size.width } ?: 0
        }
        sizeSp?.let(style::atSize)
    }
}
