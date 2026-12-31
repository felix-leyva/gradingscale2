package de.felixlf.gradingscale2.entities.features.export

import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.ImmutableList

/** One evaluation as a table needs it: what the evaluation page shows, for all its [students] in the same order. */
data class EvaluationGrades(
    val evaluationId: String,
    val evaluationName: String,
    val className: String,
    /** Empty when the rubric or its scale is gone, as nothing can be calculated then. */
    val criteria: ImmutableList<GradedCriterion>,
    val students: ImmutableList<StudentGrades>,
    /** The one the grades come from, which their percentages are written with. Null when it or the rubric is gone. */
    val gradeScale: GradeScale?,
)
