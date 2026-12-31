package de.felixlf.gradingscale2.entities.models

/** What a grade covers as `0.0..1.0` fractions, both ends inclusive at the percent decimals it was asked for. */
data class GradePercentRange(val gradeName: String, val start: Double, val end: Double)
