package de.felixlf.gradingscale2.entities.rubric

/**
 * One criterion's share of the final grade (spec §5.3). Kept in the domain (not the UI) because these are the
 * same normalised shares [RubricCalculator] weights by, and they are pure, PITest-verifiable math.
 * Fractions are of the whole grade (0.0..1.0); offsets are cumulative in reading order so any proportional
 * visual (pie, stacked bar) can lay slices out without re-summing.
 */
sealed interface CriterionShare {
    val id: String
    val name: String

    /** Position of the owning main criterion; drives the categorical colour. */
    val mainIndex: Int

    /** Weight among siblings as stored on the criterion (0..100); shown as "60 % of Vocabulary". */
    val localWeight: Int
    val shareOfTotal: Double
    val offsetOfTotal: Double
    val endOfTotal: Double

    data class Main(
        override val id: String,
        override val name: String,
        override val mainIndex: Int,
        override val localWeight: Int,
        override val shareOfTotal: Double,
        override val offsetOfTotal: Double,
        val subCount: Int,
    ) : CriterionShare {
        // Stored once: read on every draw and hit-test.
        override val endOfTotal: Double = offsetOfTotal + shareOfTotal

        // A main without sub-criteria is graded itself, so the legend says "graded directly".
        val isGradedDirectly: Boolean = subCount == 0
    }

    data class Sub(
        override val id: String,
        override val name: String,
        override val mainIndex: Int,
        override val localWeight: Int,
        override val shareOfTotal: Double,
        override val offsetOfTotal: Double,
        val subIndex: Int,
        val subCount: Int,
        val parentId: String,
        val parentName: String,
    ) : CriterionShare {
        // Stored once: read on every draw and hit-test.
        override val endOfTotal: Double = offsetOfTotal + shareOfTotal
    }
}
