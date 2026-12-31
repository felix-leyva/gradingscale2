package de.felixlf.gradingscale2.entities.features.rubric.grading

/** One main criterion in the calculation sheet. */
internal data class GradingCalculationRow(
    val criterionId: String,
    val name: String,
    /** "30" → "× 30%". */
    val weightText: String,
    val gradedCount: Int,
    val totalCount: Int,
    /** Complete only. Always up to two decimals, whatever the teacher chose. */
    val subtotalPercentText: String?,
    val subtotalGradeName: String?,
    /** weightedContribution as percent points, half up (OQ-13); null → "–". */
    val pointsText: String?,
    val damagedCount: Int = 0,
    val levelGoneCount: Int = 0,
) {
    val isComplete: Boolean = subtotalPercentText != null
}
