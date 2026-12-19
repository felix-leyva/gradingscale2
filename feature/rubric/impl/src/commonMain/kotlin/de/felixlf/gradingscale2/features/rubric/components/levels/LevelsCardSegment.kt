package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Draws one lazy item as a slice of a bordered card: rounded top on the first slice, rounded bottom on the last.
 * Every slice's bottom edge doubles as the divider, and its top edge is drawn just outside the clip (except on the
 * first slice), so adjacent slices never show a 2 dp line.
 */
internal fun Modifier.levelsCardSegment(
    isFirst: Boolean,
    isLast: Boolean,
    background: Color,
    borderColor: Color,
    cornerRadius: Dp = 12.dp,
): Modifier {
    val top = if (isFirst) cornerRadius else 0.dp
    val bottom = if (isLast) cornerRadius else 0.dp
    val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    return clip(shape).background(background).drawWithContent {
        drawContent()
        val stroke = 1.dp.toPx()
        val inset = stroke / 2
        val outlineTop = if (isFirst) inset else -stroke
        val outline = shape.createOutline(Size(size.width - stroke, size.height - inset - outlineTop), layoutDirection, this)
        translate(left = inset, top = outlineTop) { drawOutline(outline, borderColor, style = Stroke(width = stroke)) }
    }
}
