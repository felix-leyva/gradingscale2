package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade

/**
 * A write the screen has issued but not yet seen in the results. [expected] null = a clear. Kept after the use case
 * returns (phase Written) because the grades flow re-emits only later (SQL notifies after the commit, then
 * GetEvaluationResultsUseCase recalculates): in that window the entry still counts as graded / cleared for
 * auto-advance and keeps the bar on "saving…", so the count and "saved" never disagree.
 */
internal data class PendingGrade(
    val evaluationId: String,
    val target: GradeTarget,
    val expected: CriterionGrade?,
    val phase: PendingGradePhase,
    /** Monotonic per writer: a completion applies only while the map's entry for [target] still has this id. */
    val writeId: Long,
)
