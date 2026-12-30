package de.felixlf.gradingscale2.entities.models

/** What a grade covers as `0.0..1.0` fractions, both ends inclusive at the two percent decimals the app shows. */
data class GradePercentRange(val gradeName: String, val start: Double, val end: Double)
