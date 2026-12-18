package de.felixlf.gradingscale2.features.rubric.components.share

/**
 * Ring radii in px. Stored so drawing and hit-testing use the exact same geometry; the fractions are
 * unverified guesses until the screens are compared (plan OQ-5).
 */
internal data class GradeShareRings(
    val holeRadius: Float,
    val splitRadius: Float,
    val outerRadius: Float,
) {
    companion object {
        const val HOLE_FRACTION: Float = 0.50f
        const val SPLIT_FRACTION: Float = 0.76f

        fun forOuterRadius(outerRadius: Float): GradeShareRings = GradeShareRings(
            holeRadius = outerRadius * HOLE_FRACTION,
            splitRadius = outerRadius * SPLIT_FRACTION,
            outerRadius = outerRadius,
        )
    }
}
