package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation

/** One evaluation with what a list needs: how far the grading is, and who is next. */
data class EvaluationProgress(
    val evaluation: Evaluation,
    /** null only when the rubric is gone. */
    val rubricName: String?,
    val isClassArchived: Boolean,
    /** Students the evaluation lists (RosterOrder): without leavers who have no grade, unless the grades are unknown. */
    val studentCount: Int,
    /** null = unknown, because the rubric or its grade scale is gone. Never a wrong "0 of 11". */
    val doneCount: Int?,
    val hasGrades: Boolean,
    /**
     * First student in the grading order who is not finished; null when all are done or nobody is there. With unknown
     * progress nobody counts as finished, so it is the first student.
     */
    val nextStudentId: String?,
)
