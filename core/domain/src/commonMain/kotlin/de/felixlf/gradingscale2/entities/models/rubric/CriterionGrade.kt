package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.serialization.Serializable

/**
 * A persisted grade choice for one leaf criterion of a student in an evaluation.
 */
@Serializable
data class CriterionGrade(
    val evaluationId: String,
    val studentId: String,
    val criterionId: String,
    val levelKey: String,
    val exactPercent: Double? = null,
) {
    init {
        if (exactPercent != null) {
            require(exactPercent.isFinite() && exactPercent in 0.0..1.0) {
                "Exact percent must be finite and in 0.0..1.0, was $exactPercent"
            }
        }
    }
}
