package de.felixlf.gradingscale2.scaffold

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.uicomponents.atSize
import de.felixlf.gradingscale2.uicomponents.selectedLabelFontSize
import kotlinx.collections.immutable.toImmutableList

/** The size of the words in [PartsBar] and the [layout] measured with it. */
internal data class PartsBarText(
    val style: TextStyle,
    val layout: PartsBarLayout,
)

/**
 * The words keep their size as long as all of them fit [barWidthPx] without icons. In a narrower window (split screen)
 * they shrink together, at most down to the size without the user's font scale; only below that a word is cut.
 */
@Composable
internal fun rememberPartsBarText(
    words: List<String>,
    barWidthPx: Int,
    itemPaddingPx: Int,
    iconWidthPx: Int,
    allowsIcons: Boolean,
): PartsBarText {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val baseStyle = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp)
    return remember(words, barWidthPx, itemPaddingPx, iconWidthPx, allowsIcons, density, baseStyle) {
        with(density) {
            fun wordWidths(style: TextStyle) = words.map { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width }

            val scaledSp = baseStyle.fontSize.value
            val unscaledSp = scaledSp.dp.toSp().value
            val fittedSp = selectedLabelFontSize(
                scaledSp = scaledSp,
                floorSp = unscaledSp,
                maxWidthPx = barWidthPx - itemPaddingPx * words.size,
                widestWordPx = { sizeSp -> wordWidths(baseStyle.atSize(sizeSp)).sum() },
            )
            val style = baseStyle.atSize(fittedSp ?: unscaledSp)
            PartsBarText(
                style = style,
                layout = PartsBarLayout.of(
                    wordWidths = wordWidths(style).toImmutableList(),
                    barWidth = barWidthPx,
                    itemPadding = itemPaddingPx,
                    iconWidth = iconWidthPx,
                    allowsIcons = allowsIcons,
                ),
            )
        }
    }
}
