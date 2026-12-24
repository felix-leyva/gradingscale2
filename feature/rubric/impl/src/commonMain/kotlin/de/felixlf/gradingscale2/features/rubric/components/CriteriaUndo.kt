package de.felixlf.gradingscale2.features.rubric.components

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet

/** One deletion or split that can be taken back while the criteria are still [updated]. */
internal class CriteriaUndo(
    val updated: PersistentList<Criterion>,
    val previous: PersistentList<Criterion>,
    val previousCollapsedIds: PersistentSet<String>,
    val resolveMessage: suspend () -> String,
) {
    /** True when Undo removes a criterion that can be graded now, for example one that was split off. */
    val removesGradableCriteria: Boolean = !gradableIds(previous).containsAll(gradableIds(updated))

    private fun gradableIds(criteria: List<Criterion>): Set<String> =
        criteria.flatMap { main -> main.subCriteria.ifEmpty { listOf(main) } }.map { it.id }.toSet()
}
