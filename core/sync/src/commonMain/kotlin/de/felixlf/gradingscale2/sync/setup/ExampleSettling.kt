package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * The preinstalled example, which every device has under the same key: as a rubric like any other it would leave a copy at
 * nearly every sign-in. Untouched on one side, it is what the other side has. [scales] are settled already.
 */
internal class ExampleSettling(
    private val local: LocalContent,
    private val account: AccountContent,
    private val shipped: ShippedContent,
    private val scales: ImmutableList<SettledScale>,
) {
    private val exampleKey = persistentListOf(ShippedContent.EXAMPLE)
    private val theirs = account.item(ShippedContent.EXAMPLE) as SyncItem.Rubric?

    /** [mine] is a rubric here, with [move] on the scale it has now. Null if it is settled like any other. */
    fun settle(mine: SyncItem.Rubric, move: RubricMove): SettledRubric? = when {
        mine.key != ShippedContent.EXAMPLE -> null
        shipped.hasUntouchedExample(local) -> SettledRubric(settleUntouched())
        else -> settleOwn(mine)?.let { SettledRubric(it, move) }
    }

    /**
     * No evaluation has to follow it. The account decides, also with a row that cannot be read: what stayed here would be
     * written over it.
     */
    private fun settleUntouched(): UnitChange = when {
        !account.hasRows -> UnitChange()
        theirs != null -> takeAccount(theirs)
        // Known, or the first pull would discard a draft that an open editor saves before it
        account.isDeleted(ShippedContent.EXAMPLE) -> UnitChange(removed = exampleKey, known = exampleKey)
        else -> UnitChange(removed = exampleKey)
    }

    /** The example here is the teacher's work. */
    private fun settleOwn(mine: SyncItem.Rubric): UnitChange? = when {
        theirs == null -> null
        mine.hasContentOf(theirs) -> takeAccount(theirs)
        shipped.hasUntouchedExample(account) -> UnitChange(put = persistentListOf(mine), known = exampleKey)
        else -> null
    }

    /**
     * Also if only the place in the list differs: written, the row is known, and without that this device would send its own
     * over what another one changes before the first pull here.
     */
    private fun takeAccount(theirs: SyncItem.Rubric) =
        UnitChange(put = (listOf(theirs) + missingScaleOf(theirs)).toImmutableList())

    /**
     * The scale here may just have moved to another key, or was never here. One that may be incomplete waits for the download;
     * account rows whose key cannot be named are not counted, so the rubric can lack a grade until the first pull.
     */
    private fun missingScaleOf(theirs: SyncItem.Rubric): List<SyncItem> {
        val scaleId = theirs.rubric.gradeScaleId
        if (scaleId in scaleIdsAfterwards() || account.hasUnreadableGrades) return emptyList()
        return ScaleUnit.of(account.items).firstOrNull { it.id == scaleId }?.items.orEmpty()
    }

    private fun scaleIdsAfterwards(): Set<String> {
        val removed = scales.flatMap { it.change.removed }.toSet()
        val stays = local.rows.filterNot { it.key in removed } + scales.flatMap { it.change.put }
        return stays.filterIsInstance<SyncItem.GradeScale>().map { it.id }.toSet()
    }
}
