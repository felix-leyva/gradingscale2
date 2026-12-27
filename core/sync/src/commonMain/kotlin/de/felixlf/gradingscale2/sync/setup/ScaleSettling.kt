package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Rules 1 to 6, 9 and 10 for the scales, which are settled first. */
internal class ScaleSettling(
    private val local: LocalContent,
    private val account: AccountContent,
    private val builtIns: BuiltInScales,
    private val copies: ScaleCopies,
) {
    private val localScales = ScaleUnit.of(local.rows)
    private val accountScales = ScaleUnit.of(account.items).associateBy { it.id }
    private val usedScaleIds = local.storedRubrics.map { it.gradeScaleId }.toSet()
    private val twins = ScaleTwins(account, accountScales.values - localScales.mapNotNull { accountScales[it.id] }.toSet())

    fun settle(): ImmutableList<SettledScale> = localScales
        .map { if (builtIns.isUntouched(it)) settleUntouched(it) else settleOwn(it) }
        .toImmutableList()

    private fun settleUntouched(unit: ScaleUnit): SettledScale {
        val theirs = accountScales[unit.id]
        return when {
            theirs != null -> copies.takeAccount(unit, theirs)
            account.isUnreadable(unit.scale.key) || !account.hasRows -> keep()
            unit.id !in usedScaleIds -> remove(unit)
            else -> settleOwn(unit)
        }
    }

    private fun settleOwn(unit: ScaleUnit): SettledScale {
        val theirs = accountScales[unit.id]
        return when {
            theirs != null -> settleBoth(unit, theirs)
            account.isUnreadable(unit.scale.key) -> settleUnderUnreadable(unit)
            account.isDeleted(unit.scale.key) -> keep()
            unit.id in local.pinnedScaleIds -> keep()
            else -> twins.of(unit) ?: keep()
        }
    }

    private fun settleBoth(unit: ScaleUnit, theirs: ScaleUnit): SettledScale {
        val unreadable = unit.keys.filter { account.isUnreadable(it) }.toSet()
        return when {
            unit.content(unreadable) == theirs.content(unreadable) -> keep()
            builtIns.isUntouched(theirs) -> keep(known = theirs.keys)
            unit.id in local.pinnedScaleIds -> copies.copyBesideAccount(unit, theirs)
            else -> copies.copy(unit)
        }
    }

    /**
     * The account's scale cannot be read, but its grades may be. A grade which differs would be overwritten under this key,
     * so the scale here moves away; a pinned one cannot, as nothing could take its place.
     */
    private fun settleUnderUnreadable(unit: ScaleUnit): SettledScale {
        val differs = unit.grades.any { grade ->
            account.item(grade.key)?.let { ContentHash.of(it) != ContentHash.of(grade) } == true
        }
        return if (differs && unit.id !in local.pinnedScaleIds) copies.copy(unit) else keep()
    }

    private fun keep(known: List<RowKey> = emptyList()): SettledScale =
        SettledScale(UnitChange(known = known.toImmutableList()))

    private fun remove(unit: ScaleUnit): SettledScale = SettledScale(UnitChange(removed = unit.keys))
}
