package de.felixlf.gradingscale2.entities.usecases.rubric

/**
 * Aggregated usage metrics for a rubric across its evaluations and recorded criterion grades.
 *
 * Only recorded grades make a rubric "in use": an evaluation without grades can be recalculated
 * against an edited rubric without changing any visible result.
 *
 * @property gradedEvaluationCount Evaluations of this rubric with at least one recorded criterion grade.
 * @property gradedStudentCount Distinct (evaluation, student) pairs with at least one recorded criterion grade;
 * the same student graded in two evaluations counts twice. Drives [isInUse].
 * @property totalEvaluationCount All evaluations referencing this rubric, graded or not.
 */
data class RubricUsage(
    val gradedEvaluationCount: Int,
    val gradedStudentCount: Int,
    val totalEvaluationCount: Int,
) {
    /** `true` once any student has a recorded grade, which is what scale-locking and recalculation warnings key on. */
    val isInUse: Boolean = gradedStudentCount > 0
}
