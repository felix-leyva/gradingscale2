package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap

/**
 * Rules 4, 6, 9 and 11 for the rubrics, after the scales. A damaged rubric, or one with ids that cannot be rewritten, is
 * not touched: the engine compares it by its key. One of the account in a newer schema is compared like any other, because
 * the rubric here would be written over it one day.
 *
 * What is equal but for its place in the list becomes the account's row, like the example: only so it is known, and without
 * that this device would send its own over what another one changes before the first pull here.
 *
 * What differs moves away under new ids, but for the preinstalled example that nobody touched on one of the sides
 * ([ExampleSettling]).
 */
internal class RubricSettling(
    private val local: LocalContent,
    private val account: AccountContent,
    private val scaleMoves: Map<String, ScaleMove>,
    private val example: ExampleSettling,
    private val newId: () -> String,
) {
    private val twins = RubricTwins(
        account.items.filterIsInstance<SyncItem.Rubric>().filterNot { it.rubric.id in local.rubricsById },
    )

    fun settle(): ImmutableList<SettledRubric> = local.movableRubrics.map { settle(it) }.toImmutableList()

    private fun settle(stored: SyncItem.Rubric): SettledRubric {
        val scaleMove = scaleMoves[stored.rubric.gradeScaleId]
        val gradeIds = scaleMove?.gradeIds?.takeIf { stored.rubric.levelMode == LevelMode.OnePerGrade }.orEmpty()
        val mine = stored.on(scaleMove, gradeIds)
        val staying = move(stored, stored.rubric.id, emptyMap(), gradeIds)
        return example.settle(mine, staying) ?: settleLikeAnyOther(stored, mine, scaleMove, gradeIds)
    }

    private fun settleLikeAnyOther(
        stored: SyncItem.Rubric,
        mine: SyncItem.Rubric,
        scaleMove: ScaleMove?,
        gradeIds: Map<String, String>,
    ): SettledRubric {
        val theirs = account.appliedItem(stored.key) as SyncItem.Rubric?
        return when {
            theirs != null -> if (mine.hasContentOf(theirs)) keep(stored, accountRowOr(mine), gradeIds) else copy(stored, mine, gradeIds)
            // Taken to be on the scale that this one had
            account.isUnreadable(stored.key) && scaleMove != null -> copy(stored, mine, gradeIds)
            account.isDeleted(stored.key) || account.isUnreadable(stored.key) -> keep(stored, mine, gradeIds)
            else -> twins.take(mine)?.let { mergeInto(stored, mine, it, gradeIds) } ?: keep(stored, mine, gradeIds)
        }
    }

    /**
     * Not the account's of a newer schema: it cannot be recorded as known, and without that a rewritten row here would still
     * win over an edit made in between.
     */
    private fun accountRowOr(mine: SyncItem.Rubric): SyncItem = account.item(mine.key) ?: mine

    private fun SyncItem.Rubric.on(move: ScaleMove?, gradeIds: Map<String, String>): SyncItem.Rubric {
        if (move == null) return this
        return copy(rubric = rubric.renamed(rubric.id, emptyMap(), gradeIds).copy(gradeScaleId = move.toId))
    }

    private fun keep(stored: SyncItem.Rubric, row: SyncItem, gradeIds: Map<String, String>): SettledRubric =
        SettledRubric(
            change = UnitChange(removed = persistentListOf(stored.key), put = persistentListOf(row)),
            move = move(stored, stored.rubric.id, emptyMap(), gradeIds),
        )

    private fun copy(stored: SyncItem.Rubric, mine: SyncItem.Rubric, gradeIds: Map<String, String>): SettledRubric {
        val id = newId()
        val criterionIds = mine.rubric.allCriteria.associate { it.id to newId() }
        val levelIds = (mine.rubric.levelMode as? LevelMode.Custom)?.levels.orEmpty().associate { it.id to newId() }
        val copy = mine.copy(rubric = mine.rubric.renamed(id, criterionIds, levelIds))
        return SettledRubric(
            change = UnitChange(removed = persistentListOf(stored.key), put = persistentListOf(copy)),
            move = move(stored, id, criterionIds, gradeIds + levelIds),
        )
    }

    /** Criteria and levels follow by their place, which equal content guarantees. */
    private fun mergeInto(
        stored: SyncItem.Rubric,
        mine: SyncItem.Rubric,
        theirs: SyncItem.Rubric,
        gradeIds: Map<String, String>,
    ): SettledRubric {
        val criterionIds = mine.rubric.allCriteria.map { it.id }.zip(theirs.rubric.allCriteria.map { it.id }).toMap()
        val levelIds = mine.rubric.ownLevels.map { it.id }.zip(theirs.rubric.ownLevels.map { it.id }).toMap()
        return SettledRubric(
            change = UnitChange(removed = persistentListOf(stored.key), put = persistentListOf(theirs)),
            move = move(stored, theirs.rubric.id, criterionIds, gradeIds + levelIds),
        )
    }

    private fun move(
        stored: SyncItem.Rubric,
        toId: String,
        criterionIds: Map<String, String>,
        levelKeys: Map<String, String>,
    ) = RubricMove(stored.rubric.id, toId, criterionIds.toImmutableMap(), levelKeys.toImmutableMap())
}
