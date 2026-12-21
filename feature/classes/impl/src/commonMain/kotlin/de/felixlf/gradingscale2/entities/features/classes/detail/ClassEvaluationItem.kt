package de.felixlf.gradingscale2.entities.features.classes.detail

/** One row of the Evaluations card ("Rubric “Oral exam, year 9” · 4 of 6 done"). */
internal data class ClassEvaluationItem(
    val evaluationId: String,
    val name: String,
    /** null = rubric missing → "Rubric missing". */
    val rubricName: String?,
    /** null = unknown (rubric or scale missing) → no progress part, never a wrong "0 of 6". */
    val completedCount: Int?,
    val rosterCount: Int,
)
