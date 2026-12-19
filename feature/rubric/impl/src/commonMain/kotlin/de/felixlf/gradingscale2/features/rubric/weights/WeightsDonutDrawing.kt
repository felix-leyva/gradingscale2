package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import de.felixlf.gradingscale2.entities.features.rubric.weights.DonutHandle
import de.felixlf.gradingscale2.entities.features.rubric.weights.DonutSlice
import kotlinx.collections.immutable.ImmutableList

private const val CANVAS_TWELVE_OCLOCK_OFFSET = -90f

/** Matches the design SVG ring radius (`r="86"` in `viewBox="0 0 240 240"`). */
internal const val DONUT_RING_RADIUS_RATIO = 86f / 240f

internal fun DrawScope.drawWeightsDonutRing(
    slices: ImmutableList<DonutSlice>,
    handles: ImmutableList<DonutHandle>,
    sliceColors: ImmutableList<Color>,
    baseStrokeWidth: Dp,
    focusedStrokeWidth: Dp,
    handleRadius: Dp,
    handleStrokeWidth: Dp,
    trackColor: Color,
    handleFillColor: Color,
    handleStrokeColor: Color,
) {
    val ringRadius = size.minDimension * DONUT_RING_RADIUS_RATIO
    if (ringRadius <= 0f) return

    val baseStrokePx = baseStrokeWidth.toPx()
    val focusedStrokePx = focusedStrokeWidth.toPx()
    val arcTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
    val arcSize = Size(ringRadius * 2f, ringRadius * 2f)

    drawCircle(
        color = trackColor,
        radius = ringRadius,
        center = center,
        style = Stroke(width = baseStrokePx),
    )

    slices.forEach { slice ->
        if (!slice.isFocused && slice.sweepAngleDegrees > 0f) {
            drawSliceArc(
                slice = slice,
                sliceColors = sliceColors,
                fallbackColor = trackColor,
                arcTopLeft = arcTopLeft,
                arcSize = arcSize,
                strokePx = baseStrokePx,
            )
        }
    }

    // Draw the focused slice last so its thicker stroke overlaps neighbours cleanly.
    slices.firstOrNull { it.isFocused && it.sweepAngleDegrees > 0f }?.let { focusedSlice ->
        drawSliceArc(
            slice = focusedSlice,
            sliceColors = sliceColors,
            fallbackColor = trackColor,
            arcTopLeft = arcTopLeft,
            arcSize = arcSize,
            strokePx = focusedStrokePx,
        )
    }

    drawBoundaryHandles(
        handles = handles,
        ringRadius = ringRadius,
        handleRadiusPx = handleRadius.toPx(),
        handleStrokePx = handleStrokeWidth.toPx(),
        handleFillColor = handleFillColor,
        handleStrokeColor = handleStrokeColor,
    )
}

private fun DrawScope.drawSliceArc(
    slice: DonutSlice,
    sliceColors: ImmutableList<Color>,
    fallbackColor: Color,
    arcTopLeft: Offset,
    arcSize: Size,
    strokePx: Float,
) {
    val sliceColor = sliceColors.getOrElse(slice.index) { fallbackColor }
    drawArc(
        color = sliceColor,
        startAngle = slice.startAngleDegrees + CANVAS_TWELVE_OCLOCK_OFFSET,
        sweepAngle = slice.sweepAngleDegrees,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = strokePx, cap = StrokeCap.Butt),
    )
}

private fun DrawScope.drawBoundaryHandles(
    handles: ImmutableList<DonutHandle>,
    ringRadius: Float,
    handleRadiusPx: Float,
    handleStrokePx: Float,
    handleFillColor: Color,
    handleStrokeColor: Color,
) {
    handles.forEach { handle ->
        val handleCenter = WeightsDonutGeometry.handlePosition(center, ringRadius, handle.angleDegrees)
        drawCircle(color = handleFillColor, radius = handleRadiusPx, center = handleCenter)
        drawCircle(
            color = handleStrokeColor,
            radius = handleRadiusPx,
            center = handleCenter,
            style = Stroke(width = handleStrokePx),
        )
    }
}
