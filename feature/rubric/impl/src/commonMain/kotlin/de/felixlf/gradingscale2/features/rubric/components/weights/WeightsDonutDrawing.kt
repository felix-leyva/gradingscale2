package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import de.felixlf.gradingscale2.theme.RubricColors
import kotlinx.collections.immutable.ImmutableList
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val START_ANGLE_DEGREES = -90f
private const val FULL_CIRCLE_DEGREES = 360.0
private const val FULL_TURN_RADIANS = 2.0 * PI

/**
 * Draws the weights donut track, sibling slices (focused slice wider and painted on top),
 * and draggable circular divider handles between adjacent unlocked siblings.
 */
internal fun DrawScope.drawWeightsDonut(
    scope: WeightsEditorScope,
    items: ImmutableList<WeightsEditorItemState>,
    handles: ImmutableList<WeightsDonutHandle>,
    geometry: WeightsDonutGeometry,
    rubricColors: RubricColors,
    trackColor: Color,
    handleStrokeColor: Color,
) {
    val diameter = geometry.ringRadius * 2f
    val topLeft = Offset(x = center.x - geometry.ringRadius, y = center.y - geometry.ringRadius)
    val arcSize = Size(width = diameter, height = diameter)

    drawCircle(
        color = trackColor,
        radius = geometry.ringRadius,
        center = center,
        style = Stroke(width = geometry.strokeWidth),
    )

    val startAngles = computeStartAngles(items)
    drawSlices(
        items = items,
        startAngles = startAngles,
        scope = scope,
        focusedOnly = false,
        geometry = geometry,
        rubricColors = rubricColors,
        topLeft = topLeft,
        arcSize = arcSize,
    )
    drawSlices(
        items = items,
        startAngles = startAngles,
        scope = scope,
        focusedOnly = true,
        geometry = geometry,
        rubricColors = rubricColors,
        topLeft = topLeft,
        arcSize = arcSize,
    )
    drawHandles(
        handles = handles,
        geometry = geometry,
        fillColor = rubricColors.raisedCard,
        strokeColor = handleStrokeColor,
    )
}

private fun computeStartAngles(items: ImmutableList<WeightsEditorItemState>): List<Float> =
    items.runningFold(START_ANGLE_DEGREES) { angle, item ->
        angle + (item.weight * FULL_CIRCLE_DEGREES).toFloat()
    }

private fun DrawScope.drawSlices(
    items: ImmutableList<WeightsEditorItemState>,
    startAngles: List<Float>,
    scope: WeightsEditorScope,
    focusedOnly: Boolean,
    geometry: WeightsDonutGeometry,
    rubricColors: RubricColors,
    topLeft: Offset,
    arcSize: Size,
) {
    items.forEachIndexed { index, item ->
        val sweep = (item.weight * FULL_CIRCLE_DEGREES).toFloat()
        if (item.isFocused == focusedOnly && sweep > 0f) {
            val stroke = if (item.isFocused) geometry.focusedStrokeWidth else geometry.strokeWidth
            drawArc(
                color = rubricColors.weightsEditorColor(scope, index),
                startAngle = startAngles[index],
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Butt),
            )
        }
    }
}

private fun DrawScope.drawHandles(
    handles: ImmutableList<WeightsDonutHandle>,
    geometry: WeightsDonutGeometry,
    fillColor: Color,
    strokeColor: Color,
) {
    handles.forEach { handle ->
        val angleRadians = handle.boundaryFraction * FULL_TURN_RADIANS
        val handleCenter = Offset(
            x = center.x + (sin(angleRadians) * geometry.ringRadius).toFloat(),
            y = center.y - (cos(angleRadians) * geometry.ringRadius).toFloat(),
        )
        drawCircle(
            color = fillColor,
            radius = geometry.handleRadius,
            center = handleCenter,
        )
        drawCircle(
            color = strokeColor,
            radius = geometry.handleRadius,
            center = handleCenter,
            style = Stroke(width = geometry.handleStrokeWidth),
        )
    }
}
