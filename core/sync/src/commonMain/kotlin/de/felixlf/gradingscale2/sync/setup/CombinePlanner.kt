package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.ImmutableList

/**
 * Combining the data on this device with that of the account (#116): what is equal becomes one, what differs is kept
 * twice. Only says what to do to the rows here; the engine does the rest with its merge table. Pure.
 *
 * No row that is alive here gets lost. The exceptions: stale grades ([EvaluationSettling]), and built-in scales nobody
 * touched and no rubric here uses, whose version the account decides.
 */
internal object CombinePlanner {
    /** [newId] must give ids which neither side has. */
    fun plan(
        local: LocalContent,
        account: AccountContent,
        builtInScales: ImmutableList<GradeScale>,
        newId: () -> String,
    ): ImmutableList<CombineStep> {
        val copies = ScaleCopies(account, newId)
        val scales = ScaleSettling(local, account, BuiltInScales(builtInScales), copies).settle()
        val scaleMoves = scales.mapNotNull { it.move }.associateBy { it.fromId }
        val rubrics = RubricSettling(local, account, scaleMoves, newId).settle()
        val rubricMoves = rubrics.map { it.move }.associateBy { it.fromId }
        val evaluations = EvaluationSettling(local, account, rubricMoves, newId).settle()
        return CombineSteps(local, account).of(scales.map { it.change } + rubrics.map { it.change } + evaluations)
    }
}
