package de.felixlf.gradingscale2.entities.models.weightedgrade

data class WeightedGradeWithName(
    val grade: WeightedGrade,
    val name: String,
    /** The entry's percentage, without "%", and points as shown beside [name]; the caller knows the scale and the rounding. */
    val percentText: String,
    val pointsText: String,
) {
    val percentage: Double = grade.percentage
    val relativeWeight: Double = grade.weight * percentage
}
