package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

private val SHADOW_WIDTH = 8.dp
private const val SHADOW_ALPHA = 0.35f

/**
 * CSS `min-width` inside a horizontalScroll: horizontalScroll keeps the incoming minWidth (the viewport) and only makes
 * maxWidth infinite, so the content fills the viewport when it is wider than [min] and is [min] wide (and scrolls)
 * otherwise — without BoxWithConstraints and without reading the scroll in composition.
 */
internal fun Modifier.atLeastWidth(min: Dp): Modifier = layout { measurable, constraints ->
    val width = maxOf(constraints.minWidth, min.roundToPx())
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/**
 * CSS `position: sticky; left: 0` for the first column: counter-shifted by the scroll in the layout phase, drawn above
 * the scrolled cells on an opaque [background], with the board's right-hand shadow whenever the grid really scrolls
 * (read in the draw phase, so scrolling never recomposes).
 */
internal fun Modifier.gridStickyCell(scroll: ScrollState, background: Color): Modifier = this
    .offset { IntOffset(scroll.value, 0) }
    .zIndex(1f)
    .drawWithContent {
        drawContent()
        if (scroll.maxValue in 1 until Int.MAX_VALUE) {
            val shadowWidth = SHADOW_WIDTH.toPx()
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Black.copy(alpha = SHADOW_ALPHA), Color.Transparent),
                    startX = size.width,
                    endX = size.width + shadowWidth,
                ),
                topLeft = Offset(size.width, 0f),
                size = Size(shadowWidth, size.height),
            )
        }
    }
    .background(background)

/**
 * The board's group row (`position: sticky; left: 16px` name, `right: 16px` subtotal): the content is laid out as wide
 * as the visible viewport and moved along with the scroll in the placement phase, so both ends stay in view.
 */
internal fun Modifier.pinnedToViewport(scroll: ScrollState): Modifier = layout { measurable, constraints ->
    val viewport = scroll.viewportSize.takeIf { it in 1..constraints.maxWidth } ?: constraints.maxWidth
    val placeable = measurable.measure(Constraints.fixedWidth(viewport).copy(minHeight = constraints.minHeight))
    layout(constraints.maxWidth, placeable.height) { placeable.place(scroll.value, 0) }
}

/** 1 dp start border between grid columns (board `border-left: 1px solid var(--c-outline-2)`). */
internal fun Modifier.gridCellStartBorder(color: Color): Modifier = drawBehind {
    val strokeWidth = 1.dp.toPx()
    drawLine(color = color, start = Offset(strokeWidth / 2, 0f), end = Offset(strokeWidth / 2, size.height), strokeWidth = strokeWidth)
}
