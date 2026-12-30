package de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog

/** What the chosen grade covers, as percent numbers. [endText] is null when both ends read the same. */
internal data class WeightedGradeRange(val gradeName: String, val startText: String, val endText: String?)
