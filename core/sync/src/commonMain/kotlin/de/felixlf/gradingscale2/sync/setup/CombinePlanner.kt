package de.felixlf.gradingscale2.sync.setup

import kotlinx.collections.immutable.ImmutableList

/**
 * Combining the data on this device with that of the account (#116): what is equal becomes one, what differs is kept
 * twice. Only says what to do to the rows here; the engine does the rest with its merge table. Pure.
 *
 * No row that is alive here gets lost. The exceptions: stale grades ([EvaluationSettling]); built-in scales nobody
 * touched and no rubric here uses; and the example rubric nobody touched and no evaluation here uses ([ExampleSettling]). The
 * account decides about the last two. That example is no rubric that uses a scale.
 */
internal object CombinePlanner {
    /** [newId] must give ids which neither side has. */
    fun plan(
        local: LocalContent,
        account: AccountContent,
        shipped: ShippedContent,
        newId: () -> String,
    ): ImmutableList<CombineStep> {
        val copies = ScaleCopies(account, newId)
        val scales = ScaleSettling(local, account, shipped, copies).settle()
        val scaleMoves = scales.mapNotNull { it.move }.associateBy { it.fromId }
        val example = ExampleSettling(local, account, shipped, scales)
        val rubrics = RubricSettling(local, account, scaleMoves, example, newId).settle()
        val rubricMoves = rubrics.mapNotNull { it.move }.associateBy { it.fromId }
        val evaluations = EvaluationSettling(local, account, rubricMoves, newId).settle()
        return CombineSteps(local, account).of(scales.map { it.change } + rubrics.map { it.change } + evaluations)
    }
}
