package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val BarHeight = 80.dp
private val BarPadding = 4.dp
private val IndicatorWidth = 64.dp
private val IndicatorHeight = 32.dp

/** Every unselected item keeps a 44 dp touch target (spec §10.4); the selected one takes the rest for its label. */
private val UnselectedMinWidth = 44.dp

/**
 * The phone bottom bar (#46, OQ-7 follow-up "selected label only"): five destinations do not fit five labels, so only the
 * selected item shows its label and is as wide as that label needs; the others are icons sharing the rest. Every item
 * keeps its label as its accessibility description. The label wraps only between words (at most 2 lines) and is never
 * ellipsized: when its widest word does not fit at the user's font scale it shrinks, at most down to the unscaled size
 * ([selectedLabelFontSize]); if it does not fit even then, the item shows no label.
 * BoxWithConstraints is kept on purpose: the label's size, and whether it shows, depend on the bar's width in composition.
 */
@Composable
internal fun CompactNavigationBar(
    selected: Destinations,
    onSelect: (Destinations) -> Unit,
    containerColor: Color,
    colors: CompactNavigationBarColors,
    modifier: Modifier = Modifier,
) {
    Surface(color = containerColor, modifier = modifier) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().windowInsetsPadding(NavigationBarDefaults.windowInsets)) {
            val others = Destinations.entries.size - 1
            val selectedMaxWidth = maxOf(IndicatorWidth, maxWidth - BarPadding * 2 - UnselectedMinWidth * others)
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = BarHeight).padding(horizontal = BarPadding).selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Destinations.entries.forEach { destination ->
                    val label = stringResource(destination.label)
                    val onClick = { onSelect(destination) }
                    if (destination == selected) {
                        SelectedItem(destination, label, selectedMaxWidth, colors, onClick)
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = BarHeight)
                                .selectable(selected = false, onClick = onClick, role = Role.Tab)
                                .clearAndSetSemantics { contentDescription = label },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(imageVector = destination.icon, contentDescription = null, tint = colors.unselected)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedItem(destination: Destinations, label: String, maxWidth: Dp, colors: CompactNavigationBarColors, onClick: () -> Unit) {
    val labelStyle = fittedLabelStyle(label, MaterialTheme.typography.labelMedium, maxWidth)
    Column(
        modifier = Modifier
            .widthIn(min = IndicatorWidth, max = maxWidth)
            .heightIn(min = BarHeight)
            .selectable(selected = true, onClick = onClick, role = Role.Tab)
            .clearAndSetSemantics { contentDescription = label }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(IndicatorWidth, IndicatorHeight).clip(CircleShape).background(colors.indicator),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = destination.icon, contentDescription = null, tint = colors.selected)
        }
        if (labelStyle != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = label, style = labelStyle, color = colors.selected, textAlign = TextAlign.Center, softWrap = true, maxLines = 2)
        }
    }
}

/**
 * [style] at the size [selectedLabelFontSize] picks for [label] in [maxWidth], or null when no size down to the
 * unscaled one fits (no label). The floor is the theme size in dp, converted back to sp in this density: dividing by
 * fontScale would be wrong where font scaling is non-linear (Android 14+).
 */
@Composable
internal fun fittedLabelStyle(label: String, style: TextStyle, maxWidth: Dp): TextStyle? {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(label, style, maxWidth, density) {
        val maxWidthPx = with(density) { maxWidth.roundToPx() }
        val floorSp = with(density) { style.fontSize.value.dp.toSp() }.value
        val words = label.split(' ').filter { it.isNotEmpty() }
        val sizeSp = selectedLabelFontSize(scaledSp = style.fontSize.value, floorSp = floorSp, maxWidthPx = maxWidthPx) { sizeSp ->
            val sized = style.atSize(sizeSp)
            words.maxOfOrNull { word -> measurer.measure(word, sized, softWrap = false, maxLines = 1).size.width } ?: 0
        }
        sizeSp?.let(style::atSize)
    }
}

/** The style at [sizeSp] with em-based line height and letter spacing, so both shrink with the text (§2.8). */
internal fun TextStyle.atSize(sizeSp: Float): TextStyle {
    val baseSp = fontSize.value
    fun TextUnit.relative(): TextUnit = if (isSp) (value / baseSp).em else this
    return copy(fontSize = sizeSp.sp, lineHeight = lineHeight.relative(), letterSpacing = letterSpacing.relative())
}

@Composable
private fun CompactNavigationBarPreview(darkTheme: Boolean, selected: Destinations) = AppTheme(darkTheme = darkTheme) {
    CompactNavigationBar(
        selected = selected,
        onSelect = {},
        containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
        colors = compactNavigationBarColors(),
    )
}

@Preview(widthDp = 360)
@Composable
private fun CompactNavigationBarLightPreview() = CompactNavigationBarPreview(
    darkTheme = false,
    selected = Destinations.WeightedGradeCalculator,
)

@Preview(widthDp = 360)
@Composable
private fun CompactNavigationBarDarkPreview() = CompactNavigationBarPreview(darkTheme = true, selected = Destinations.RubricsAndClasses)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun CompactNavigationBarHugeFontPreview() = CompactNavigationBarPreview(darkTheme = false, selected = Destinations.GradeImporter)
