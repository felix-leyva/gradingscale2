package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricMergeReport

/**
 * What [CombineWithStoredRubricUseCase] found: [stored] as it is now, and [merged], what the editor should go on with.
 * [report] says what [merged] has from storage that the editor did not have.
 */
data class CombinedRubric(
    val stored: Rubric,
    val merged: Rubric,
    val report: RubricMergeReport,
)
