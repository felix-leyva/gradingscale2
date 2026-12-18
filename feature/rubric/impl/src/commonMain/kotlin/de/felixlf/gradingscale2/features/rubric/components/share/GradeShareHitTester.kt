package de.felixlf.gradingscale2.features.rubric.components.share

import de.felixlf.gradingscale2.entities.rubric.CriterionShare
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

/** Pure tap geometry so slice selection is unit-testable without a Compose runtime. */
internal object GradeShareHitTester {
    /**
     * Cumulative offsets carry IEEE-754 error (Accents + Conjugation ends at 0.6000000000000001 instead of
     * 0.6; mains 6/57/37 end at 0.9999999999999999), so fraction comparisons use this tolerance instead of
     * exact Double equality.
     */
    const val ANGULAR_EPSILON: Double = 1e-9

    /** 0.0..<1.0 of the circle, 0 at 12 o'clock, clockwise in screen coordinates (y grows down). */
    fun circleFraction(dx: Float, dy: Float): Double {
        val turns = atan2(dx.toDouble(), -dy.toDouble()) / (2 * PI)
        // Shifting into 0.0..2.0 before the remainder keeps a tiny negative turn from rounding up to exactly 1.0.
        return (turns % 1.0 + 1.0) % 1.0
    }

    /**
     * Id of the slice under (dx, dy) relative to the centre, or null for the hole, outside the pie, or a pie
     * without any weighted slice. Inner ring (hole ≤ d < split) hits mains; outer ring (split ≤ d ≤ outer)
     * hits the subs of the main under the tap, and a graded-directly main owns its outer span too (OQ-3).
     */
    fun hitTest(breakdown: GradeShareBreakdown, rings: GradeShareRings, dx: Float, dy: Float): String? {
        val distance = hypot(dx, dy)
        if (distance < rings.holeRadius || distance > rings.outerRadius) return null
        val fraction = circleFraction(dx, dy)
        val main = sliceAt(breakdown.mains, fraction) ?: return null
        if (distance < rings.splitRadius || main.isGradedDirectly) return main.id
        return sliceIdAt(breakdown.subsOf(main.id), fraction)
    }

    /**
     * Id of the slice among the contiguous, ordered [shares] that owns [fraction]. A slice owns
     * [offset - ε, end - ε); zero-sweep slices are never returned; anything at or past the last weighted
     * slice's offset belongs to it, so rounding never leaves a dead gap just before 12 o'clock (1.0).
     */
    fun sliceIdAt(shares: List<CriterionShare>, fraction: Double): String? = sliceAt(shares, fraction)?.id

    private fun <T : CriterionShare> sliceAt(shares: List<T>, fraction: Double): T? {
        val weighted = shares.filter { it.shareOfTotal > 0.0 }
        return weighted.firstOrNull { fraction >= it.offsetOfTotal - ANGULAR_EPSILON && fraction < it.endOfTotal - ANGULAR_EPSILON }
            ?: weighted.lastOrNull()?.takeIf { fraction >= it.offsetOfTotal - ANGULAR_EPSILON }
    }
}
