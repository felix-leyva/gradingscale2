package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.isLargeFontScale
import org.jetbrains.compose.resources.stringResource

private val BarHeight = 48.dp
private val BarPadding = 4.dp
private val PillHeight = 36.dp
private val PillMargin = 4.dp
private val PillPadding = 6.dp
private val IconSize = 18.dp
private val IconSpacing = 6.dp

/**
 * The second bar of a phone: the parts of "Rubrics & Classes", above the main bar. Always [BarHeight] high, because
 * grading needs the height on a small phone: the words stop growing at 130 % text, and icons only show where they leave
 * every word whole.
 * BoxWithConstraints is kept on purpose: which icons and widths are used depends on the bar's width in composition.
 */
@Composable
internal fun PartsBar(
    selected: RubricPart,
    onSelect: (RubricPart) -> Unit,
    colors: PartsNavigationColors,
    modifier: Modifier = Modifier,
) {
    val isLargeText = isLargeFontScale()
    Surface(color = colors.container, contentColor = colors.items.unselected, modifier = modifier) {
        CappedLabelScale {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(NavigationBarDefaults.windowInsets.only(WindowInsetsSides.Horizontal)),
            ) {
                // Rounded one by one, as the modifiers below do it: a sum rounded once can be too small and cut a word.
                val text = with(LocalDensity.current) {
                    rememberPartsBarText(
                        words = RubricPart.entries.map { stringResource(it.label) },
                        barWidthPx = constraints.maxWidth - BarPadding.roundToPx() * 2,
                        itemPaddingPx = (PillMargin.roundToPx() + PillPadding.roundToPx()) * 2,
                        iconWidthPx = IconSize.roundToPx() + IconSpacing.roundToPx(),
                        allowsIcons = !isLargeText,
                    )
                }
                Row(modifier = Modifier.fillMaxWidth().height(BarHeight).padding(horizontal = BarPadding).selectableGroup()) {
                    RubricPart.entries.forEachIndexed { index, part ->
                        PartsBarItem(
                            part = part,
                            isSelected = part == selected,
                            showsIcon = text.layout.showsIcons,
                            style = text.style,
                            onClick = { onSelect(part) },
                            colors = colors.items,
                            modifier = Modifier.weight(text.layout.itemWidths[index].toFloat()),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PartsBarItem(
    part: RubricPart,
    isSelected: Boolean,
    showsIcon: Boolean,
    style: TextStyle,
    onClick: () -> Unit,
    colors: CompactNavigationBarColors,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (isSelected) colors.selected else colors.unselected
    Box(
        modifier = modifier.fillMaxHeight().selectable(selected = isSelected, onClick = onClick, role = Role.Tab),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = PillMargin)
                .fillMaxWidth()
                .height(PillHeight)
                .clip(CircleShape)
                .then(if (isSelected) Modifier.background(colors.indicator) else Modifier)
                .padding(horizontal = PillPadding),
            horizontalArrangement = Arrangement.spacedBy(IconSpacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showsIcon) {
                Icon(imageVector = part.icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(IconSize))
            }
            Text(text = stringResource(part.label), style = style, color = contentColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** With the main bar below, as on a phone. */
@Composable
private fun PartsBarPreview(darkTheme: Boolean, selected: RubricPart, isEditing: Boolean) = AppTheme(darkTheme = darkTheme) {
    Column {
        PartsBar(selected = selected, onSelect = {}, colors = if (isEditing) editingPartsColors() else neutralPartsColors())
        IconNavigationBar(
            selected = Destinations.RubricsAndClasses,
            onSelect = {},
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            colors = compactNavigationBarColors(),
        )
    }
}

@Preview(widthDp = 360)
@Composable
private fun PartsBarLightPreview() = PartsBarPreview(darkTheme = false, selected = RubricPart.Evaluations, isEditing = false)

@Preview(widthDp = 360)
@Composable
private fun PartsBarEditingDarkPreview() = PartsBarPreview(darkTheme = true, selected = RubricPart.Rubrics, isEditing = true)

@Preview(widthDp = 320, fontScale = 1.3f)
@Composable
private fun PartsBarLargeFontPreview() = PartsBarPreview(darkTheme = false, selected = RubricPart.Classes, isEditing = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PartsBarHugeFontDarkPreview() = PartsBarPreview(darkTheme = true, selected = RubricPart.Evaluations, isEditing = false)
