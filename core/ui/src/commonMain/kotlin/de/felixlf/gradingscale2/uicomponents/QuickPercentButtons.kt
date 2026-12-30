package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.quick_percent_full
import de.felixlf.gradingscale2.core.ui.resources.quick_percent_zero
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val BUTTON_SHAPE = RoundedCornerShape(12.dp)
private val COMPACT_BUTTON_SHAPE = RoundedCornerShape(8.dp)

/**
 * "★ 100%" and "✕ 0%". Granular callbacks only, because rubric grading toggles and the weighted dialog only sets.
 * [contentDescription] gets "100%" / "0%" and replaces it for a screen reader, so it has to say it again.
 * [isCompact] is for the desktop grid: small buttons that wrap in a narrow cell; else two equal ones, at least 48 dp high,
 * below each other where large text leaves no room for both.
 */
@Composable
fun QuickPercentButtons(
    selected: QuickPercent?,
    contentDescription: @Composable (percentText: String) -> String,
    onClick: (QuickPercent) -> Unit,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false,
) {
    if (isCompact) {
        FlowRow(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            QuickPercent.entries.forEach { percent ->
                QuickPercentButton(percent, percent == selected, contentDescription, onClick, isCompact = true)
            }
        }
    } else {
        EqualOrStacked(modifier = modifier) {
            QuickPercent.entries.forEach { percent ->
                QuickPercentButton(percent, percent == selected, contentDescription, onClick, isCompact = false)
            }
        }
    }
}

/**
 * Equal widths side by side, or each on its own line when the widest content does not fit in an equal share. A
 * weighted Row or FlowRow would squeeze the buttons and cut the percent sign under large text.
 */
@Composable
private fun EqualOrStacked(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val gap = 8.dp.roundToPx()
        val widest = measurables.maxOf { it.maxIntrinsicWidth(Constraints.Infinity) }
        val needed = widest * measurables.size + gap * (measurables.size - 1)
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else needed
        val isStacked = needed > width
        val itemWidth = if (isStacked) width else (width - gap * (measurables.size - 1)) / measurables.size
        val placeables = measurables.map { it.measure(Constraints(minWidth = itemWidth, maxWidth = itemWidth)) }
        val height = if (isStacked) {
            placeables.sumOf { it.height } + gap * (placeables.size - 1)
        } else {
            placeables.maxOf { it.height }
        }
        layout(width, height) {
            placeables.forEachIndexed { index, placeable ->
                if (isStacked) {
                    placeable.placeRelative(x = 0, y = index * (placeable.height + gap))
                } else {
                    placeable.placeRelative(x = index * (itemWidth + gap), y = 0)
                }
            }
        }
    }
}

/** Colours switch at once: an animation would freeze the desktop window while it is resized. */
@Composable
private fun QuickPercentButton(
    percent: QuickPercent,
    isSelected: Boolean,
    contentDescription: @Composable (percentText: String) -> String,
    onClick: (QuickPercent) -> Unit,
    isCompact: Boolean,
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = if (isCompact) COMPACT_BUTTON_SHAPE else BUTTON_SHAPE
    val contentColor = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant
    val percentText = quickPercentText(percent)
    val label = contentDescription(percentText)
    Row(
        modifier = Modifier
            .heightIn(min = if (isCompact) 28.dp else 48.dp)
            .clip(shape)
            .background(if (isSelected) colorScheme.primaryContainer else colorScheme.surface)
            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colorScheme.primary else colorScheme.outline, shape)
            .selectable(selected = isSelected, role = Role.Button) { onClick(percent) }
            .semantics { this.contentDescription = label }
            .padding(horizontal = if (isCompact) 6.dp else 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (percent == QuickPercent.Full) Icons.Rounded.Star else Icons.Rounded.Close,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(if (isCompact) 14.dp else 20.dp),
        )
        Text(
            text = percentText,
            style = if (isCompact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun quickPercentText(percent: QuickPercent): String = when (percent) {
    QuickPercent.Full -> stringResource(Res.string.quick_percent_full)
    QuickPercent.Zero -> stringResource(Res.string.quick_percent_zero)
}

@Composable
private fun QuickPercentButtonsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null, QuickPercent.Full, QuickPercent.Zero).forEach { selected ->
                QuickPercentButtons(selected, contentDescription = { it }, onClick = {}, modifier = Modifier.fillMaxWidth())
            }
            // The room in a row header and the least room in a column header of the desktop grid.
            listOf(158.dp, 124.dp).forEach { width ->
                QuickPercentButtons(
                    selected = QuickPercent.Full,
                    contentDescription = { it },
                    onClick = {},
                    modifier = Modifier.width(width),
                    isCompact = true,
                )
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun QuickPercentButtonsLightPreview() = QuickPercentButtonsPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun QuickPercentButtonsDarkPreview() = QuickPercentButtonsPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun QuickPercentButtonsHugeFontPreview() = QuickPercentButtonsPreview(darkTheme = false)
