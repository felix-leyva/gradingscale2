package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation

/** The stored evaluation as three states, so "not loaded yet" never reads as "deleted". */
internal sealed interface StoredEvaluation {
    data object Loading : StoredEvaluation

    data object Missing : StoredEvaluation

    data class Found(val evaluation: Evaluation) : StoredEvaluation
}
