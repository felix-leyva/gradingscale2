package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.rubric.RubricResult
import kotlinx.collections.immutable.toImmutableList

/**
 * The result as the screen showed it before #122, for a build with the release switch off: a grade whose level is gone
 * reads as not graded. Its numbers do not change, because such a grade does not count either way.
 */
internal fun RubricResult.withoutGoneLevels(): RubricResult = copy(
    mainCriteria = mainCriteria
        .map { main -> main.copy(leaves = main.leaves.map { it.copy(isLevelGone = false) }.toImmutableList()) }
        .toImmutableList(),
)
