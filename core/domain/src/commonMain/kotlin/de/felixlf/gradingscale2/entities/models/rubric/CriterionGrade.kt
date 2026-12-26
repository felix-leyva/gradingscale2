package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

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
    /**
     * A stored [exactPercent] outside `0.0..1.0` (NaN and ±∞ included). Marked rather than refused, so that one bad value
     * neither breaks loading nor gets lost: it is kept as stored until the teacher chooses again or clears it.
     */
    @Transient
    val isDamaged: Boolean = exactPercent != null && !(exactPercent.isFinite() && exactPercent in 0.0..1.0)
}
