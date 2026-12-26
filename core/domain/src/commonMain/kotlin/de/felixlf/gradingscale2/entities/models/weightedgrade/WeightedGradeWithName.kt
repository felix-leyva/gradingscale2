package de.felixlf.gradingscale2.entities.models.weightedgrade

data class WeightedGradeWithName(
    val grade: WeightedGrade,
    val name: String,
    /** The entry's points as shown beside [name]; formatted by the caller so it matches that grade. */
    val pointsText: String,
) {
    val percentage: Double = grade.percentage
    val relativeWeight: Double = grade.weight * percentage
}
