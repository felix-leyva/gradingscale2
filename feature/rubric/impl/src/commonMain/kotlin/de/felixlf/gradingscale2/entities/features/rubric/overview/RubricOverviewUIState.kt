package de.felixlf.gradingscale2.entities.features.rubric.overview

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/** Placeholder editor content (#20 replaces it): a missing rubric shows only the back arrow. */
internal data class RubricOverviewUIState(
    val isLoading: Boolean,
    val rubric: Rubric?,
    val gradeScale: GradeScale?,
) {
    companion object {
        val Loading: RubricOverviewUIState = RubricOverviewUIState(isLoading = true, rubric = null, gradeScale = null)
    }
}
