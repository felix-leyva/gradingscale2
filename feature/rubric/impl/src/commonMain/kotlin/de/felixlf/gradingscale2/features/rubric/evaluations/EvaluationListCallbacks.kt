package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.runtime.Immutable
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationFilter

/** What can be tapped in the evaluation list. */
@Immutable
internal data class EvaluationListCallbacks(
    val onNewEvaluation: () -> Unit = {},
    /** The empty list while no rubric can be used. */
    val onNewRubric: () -> Unit = {},
    val onChooseFilter: (EvaluationFilter) -> Unit = {},
    /** The card. */
    val onOpen: (evaluationId: String) -> Unit = {},
    /** "Start" / "Continue" with the next student. */
    val onStartGrading: (evaluationId: String, studentId: String) -> Unit = { _, _ -> },
)
