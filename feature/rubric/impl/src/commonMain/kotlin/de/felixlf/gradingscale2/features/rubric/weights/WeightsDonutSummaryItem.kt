package de.felixlf.gradingscale2.features.rubric.weights

/** One entry of the weights donut's text alternative; pure so order, blank-name flag and lock state are unit-testable. */
internal data class WeightsDonutSummaryItem(
    val name: String,
    // Flagged, not replaced: "Name missing" is a string resource resolved in the composable.
    val isNameMissing: Boolean,
    val weightPercent: Int,
    val isLocked: Boolean,
)
