package de.felixlf.gradingscale2.entities.usecases.rubric

/**
 * Aggregated grade counts for a criterion (and any sub-criteria when querying a main criterion),
 * used to drive delete confirmation prompts when a criterion already has grades.
 */
data class CriterionGradeCount(
    val gradeCount: Int,
    val studentCount: Int,
    val evaluationCount: Int,
) {
    val hasGrades: Boolean = gradeCount > 0
}
