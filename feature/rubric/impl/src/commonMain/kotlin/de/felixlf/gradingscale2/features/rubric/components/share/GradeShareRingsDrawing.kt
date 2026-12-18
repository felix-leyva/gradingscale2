package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import de.felixlf.gradingscale2.entities.rubric.CriterionShare
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.theme.RubricColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Alpha of slices outside the highlight (OQ-4). */
internal const val GRADE_SHARE_FADED_ALPHA: Float = 0.30f

private const val DEGREES_PER_TURN = 360f
private const val TWELVE_O_CLOCK_DEGREES = -90f

/**
 * Draws the two rings. Gaps are painted last in [gapColor] instead of shortening arcs: as long as it equals the
 * container background this looks like real gaps while keeping the geometry identical to the hit-tester (OQ-5).
 */
internal fun DrawScope.drawGradeShareRings(
    breakdown: GradeShareBreakdown,
    selection: GradeShareSelection,
    rubricColors: RubricColors,
    trackColor: Color,
    gapColor: Color,
    gapWidth: Float,
) {
    val rings = GradeShareRings.forOuterRadius(size.minDimension / 2f)
    drawBand(trackColor, startFraction = 0.0, sweepFraction = 1.0, innerRadius = rings.holeRadius, outerRadius = rings.outerRadius)
    breakdown.orderedShares.filter { it.shareOfTotal > 0.0 }.forEach { share ->
        val color = rubricColors.shareColor(share).copy(alpha = if (selection.isEmphasized(share)) 1f else GRADE_SHARE_FADED_ALPHA)
        val innerRadius = if (share is CriterionShare.Main) rings.holeRadius else rings.splitRadius
        val outerRadius = if (share is CriterionShare.Main && !share.isGradedDirectly) rings.splitRadius else rings.outerRadius
        drawBand(color, share.offsetOfTotal, share.shareOfTotal, innerRadius, outerRadius)
    }
    drawGaps(breakdown, rings, gapColor, gapWidth)
}

private fun DrawScope.drawGaps(
    breakdown: GradeShareBreakdown,
    rings: GradeShareRings,
    gapColor: Color,
    gapWidth: Float,
) {
    val weightedMains = breakdown.mains.filter { it.shareOfTotal > 0.0 }
    val outerSegments = breakdown.orderedShares.filter { share ->
        share.shareOfTotal > 0.0 && (share is CriterionShare.Sub || (share is CriterionShare.Main && share.isGradedDirectly))
    }
    weightedMains.takeIf { it.size > 1 }?.forEach { main ->
        drawRadialGap(gapColor, gapWidth, main.offsetOfTotal, rings.holeRadius, rings.splitRadius)
    }
    outerSegments.takeIf { it.size > 1 }?.forEach { segment ->
        drawRadialGap(gapColor, gapWidth, segment.offsetOfTotal, rings.splitRadius, rings.outerRadius)
    }
    weightedMains.filterNot { it.isGradedDirectly }.forEach { main ->
        drawArcAt(gapColor, main.offsetOfTotal, main.shareOfTotal, rings.splitRadius, gapWidth)
    }
}

private fun DrawScope.drawBand(
    color: Color,
    startFraction: Double,
    sweepFraction: Double,
    innerRadius: Float,
    outerRadius: Float,
) = drawArcAt(color, startFraction, sweepFraction, radius = (innerRadius + outerRadius) / 2f, strokeWidth = outerRadius - innerRadius)

private fun DrawScope.drawArcAt(
    color: Color,
    startFraction: Double,
    sweepFraction: Double,
    radius: Float,
    strokeWidth: Float,
) = drawArc(
    color = color,
    startAngle = TWELVE_O_CLOCK_DEGREES + startFraction.toFloat() * DEGREES_PER_TURN,
    sweepAngle = sweepFraction.toFloat() * DEGREES_PER_TURN,
    useCenter = false,
    topLeft = Offset(center.x - radius, center.y - radius),
    size = Size(radius * 2f, radius * 2f),
    style = Stroke(width = strokeWidth),
)

private fun DrawScope.drawRadialGap(
    color: Color,
    width: Float,
    fraction: Double,
    fromRadius: Float,
    toRadius: Float,
) {
    val angle = fraction * 2 * PI - PI / 2
    val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
    drawLine(color = color, start = center + direction * fromRadius, end = center + direction * toRadius, strokeWidth = width)
}
