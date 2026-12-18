package de.felixlf.gradingscale2.entities.rubric

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Immutable pie/legend input built by [GradeShareCalculator]. The legend order is stored once because every
 * draw, legend pass and accessibility summary reads it.
 */
data class GradeShareBreakdown(
    val mains: ImmutableList<CriterionShare.Main>,
    val subs: ImmutableList<CriterionShare.Sub>,
) {
    /** Legend and accessibility order: each main directly followed by its own subs. */
    val orderedShares: ImmutableList<CriterionShare> =
        mains.flatMap { main -> listOf(main) + subsOf(main.id) }.toImmutableList()

    /** A null id (nothing selected) matches nothing because every share has an id. */
    fun shareById(id: String?): CriterionShare? = orderedShares.firstOrNull { it.id == id }

    fun subsOf(mainId: String): ImmutableList<CriterionShare.Sub> = subs.filter { it.parentId == mainId }.toImmutableList()

    companion object {
        val Empty: GradeShareBreakdown = GradeShareBreakdown(mains = persistentListOf(), subs = persistentListOf())
    }
}
