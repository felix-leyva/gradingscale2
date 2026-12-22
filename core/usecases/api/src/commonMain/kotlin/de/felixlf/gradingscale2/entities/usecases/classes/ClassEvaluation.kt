package de.felixlf.gradingscale2.entities.usecases.classes

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation

/**
 * One row of the Evaluations card ("Rubric “Oral exam, year 9” · 4 of 6 done"). [rubricName] is null only when the
 * rubric is missing; [completedCount] is null when no result can be computed (rubric or scale missing), so the card
 * never shows a wrong "0 of 6" (OQ-8). [rosterCount] counts the students the evaluation lists, so without leavers who
 * have no grade (RosterOrder); the default counts every stored row, for when the grades are unknown.
 */
data class ClassEvaluation(
    val evaluation: Evaluation,
    val rubricName: String?,
    val completedCount: Int?,
    val rosterCount: Int = evaluation.students.size,
)
