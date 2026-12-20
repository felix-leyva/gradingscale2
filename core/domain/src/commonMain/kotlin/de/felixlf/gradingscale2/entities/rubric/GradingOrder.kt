package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Rubric

/** Where the grading sheet goes after a choice ("Go to the next criterion after choosing"). */
object GradingOrder {
    /**
     * The criterion the level sheet moves to after [chosenLeafId] was graded: the first id of Rubric.leafCriterionIds
     * (insertion-ordered: mains in rubric order, a main without subs itself, else its subs) that is neither in
     * [gradedLeafIds] nor [chosenLeafId]. It may jump back to an earlier gap (board rule: no gap is left behind).
     * Null when every leaf is graded, so the sheet closes.
     */
    fun nextAfterChoosing(rubric: Rubric, gradedLeafIds: Set<String>, chosenLeafId: String): String? =
        rubric.leafCriterionIds.firstOrNull { it != chosenLeafId && it !in gradedLeafIds }
}
