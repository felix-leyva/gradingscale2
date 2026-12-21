package de.felixlf.gradingscale2.features.classes.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Draws one item's slice of a bordered, rounded card, so a card can span several lazy items (each row stays its own
 * item and the list stays lazy). The full card shape is drawn taller than the item and clipped to it: a middle slice
 * shows only the side borders, the ends show their rounded corners.
 */
internal fun Modifier.cardSegment(position: SegmentPosition, cornerRadius: Dp, color: Color, borderColor: Color): Modifier =
    drawBehind {
        val radius = cornerRadius.toPx()
        val strokeWidth = 1.dp.toPx()
        val overhang = radius + strokeWidth
        val top = if (position.roundsTop) 0f else -overhang
        val height = size.height - top + if (position.roundsBottom) 0f else overhang
        clipRect {
            drawRoundRect(color = color, topLeft = Offset(0f, top), size = Size(size.width, height), cornerRadius = CornerRadius(radius))
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(strokeWidth / 2, top + strokeWidth / 2),
                size = Size(size.width - strokeWidth, height - strokeWidth),
                cornerRadius = CornerRadius(radius - strokeWidth / 2),
                style = Stroke(width = strokeWidth),
            )
        }
    }
