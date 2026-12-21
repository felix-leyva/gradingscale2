package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * [header], a [slot] that scrolls itself, then an optional [footer]: like a Column whose slot has weight(1f) —
 * filling the rest when [slotFillsHeight], otherwise `fill = false`. When header and footer grow so much (large font
 * scale, short window) that the slot would get less than [minSlotHeight], the slot keeps [minSlotHeight] and the whole
 * layout scrolls instead, so the slot never collapses to nothing (spec §11). Otherwise it looks like the Column.
 */
@Composable
internal fun MinHeightSlotLayout(
    minSlotHeight: Dp,
    gap: Dp,
    header: @Composable () -> Unit,
    slot: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    slotFillsHeight: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
) {
    BoxWithConstraints(modifier = modifier) {
        val viewport = constraints
        Layout(
            content = {
                header()
                slot()
                footer?.invoke()
            },
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val wrap = Constraints(minWidth = width, maxWidth = width)
            val gapPx = gap.roundToPx()
            val headerPlaceable = measurables[0].measure(wrap)
            val footerPlaceable = measurables.getOrNull(2)?.measure(wrap)
            val fixedHeight = headerPlaceable.height + gapPx + (footerPlaceable?.let { it.height + gapPx } ?: 0)
            val slotMax = if (viewport.hasBoundedHeight) {
                maxOf(minSlotHeight.roundToPx(), viewport.maxHeight - fixedHeight)
            } else {
                Constraints.Infinity
            }
            val slotMin = if (slotFillsHeight && slotMax != Constraints.Infinity) slotMax else 0
            val slotPlaceable = measurables[1].measure(Constraints(width, width, slotMin, slotMax))
            layout(width, fixedHeight + slotPlaceable.height) {
                headerPlaceable.placeRelative(0, 0)
                slotPlaceable.placeRelative(0, headerPlaceable.height + gapPx)
                footerPlaceable?.placeRelative(0, headerPlaceable.height + gapPx + slotPlaceable.height + gapPx)
            }
        }
    }
}

@Composable
private fun MinHeightSlotLayoutPreview() = AppTheme {
    MinHeightSlotLayout(
        minSlotHeight = 160.dp,
        gap = 12.dp,
        header = { Text(text = "Tap a criterion to write what each grade means for it.") },
        slot = {
            Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
                Text(text = "Self-scrolling slot", modifier = Modifier.fillMaxWidth())
            }
        },
        footer = { Text(text = "In use: applying recalculates the final grades of 34 students.") },
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    )
}

@Preview(widthDp = 320, heightDp = 400)
@Composable
private fun MinHeightSlotLayoutDefaultPreview() = MinHeightSlotLayoutPreview()

@Preview(widthDp = 320, heightDp = 400, fontScale = 2f)
@Composable
private fun MinHeightSlotLayoutHugeFontPreview() = MinHeightSlotLayoutPreview()
