package de.felixlf.gradingscale2.uicomponents

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The boards' 1 dp dashed card outline; Modifier.border cannot draw dashes. The gaps are as long as [dashLength]. */
fun Modifier.dashedBorder(color: Color, cornerRadius: Dp, dashLength: Dp = 3.dp): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    val dash = dashLength.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(cornerRadius.toPx()),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
    )
}
