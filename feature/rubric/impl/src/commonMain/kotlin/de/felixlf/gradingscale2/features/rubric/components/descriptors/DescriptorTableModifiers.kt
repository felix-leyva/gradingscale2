package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/** 1 dp right border of every table cell (design: `border-right: 1px solid var(--c-outline-2)`). */
internal fun Modifier.descriptorCellEndBorder(color: Color): Modifier = drawBehind {
    val strokeWidth = 1.dp.toPx()
    val x = size.width - strokeWidth / 2
    drawLine(color = color, start = Offset(x, 0f), end = Offset(x, size.height), strokeWidth = strokeWidth)
}

/**
 * CSS `position: sticky; left: 0` equivalent: counter-shifts the cell by the horizontal scroll in the layout phase
 * (no recomposition per scroll frame), drawn above the scrolled cells on an opaque [background].
 */
internal fun Modifier.descriptorStickyCell(stickyOffsetPx: () -> Int, background: Color): Modifier = this
    .offset { IntOffset(stickyOffsetPx(), 0) }
    .zIndex(1f)
    .background(background)
