package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion

/**
 * An edit that gives a directly graded criterion its first sub-criterion. From then on it is graded through its subs,
 * so the grades given for it are deleted. The variant decides the title of the question.
 */
@Immutable
internal sealed interface CriterionSplit {
    /** The criterion that would stop being a leaf. */
    val criterion: Criterion

    @Immutable
    data class AddSub(override val criterion: Criterion) : CriterionSplit

    @Immutable
    data class MoveSub(override val criterion: Criterion, val movedName: String) : CriterionSplit
}
