package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap

/** The changes of a scale that write rows: the account's version (rule 1), a copy under new ids (rule 6), or both. */
internal class ScaleCopies(private val account: AccountContent, private val newId: () -> String) {
    /**
     * The account's version is written over the one here, and every other grade goes, also one whose row on the account
     * cannot be decoded: left here, it would be written over that row later. Only for a scale that nothing here uses.
     */
    fun takeAccount(unit: ScaleUnit, theirs: ScaleUnit): SettledScale =
        SettledScale(UnitChange(removed = unit.keys, put = theirs.items))

    /** Both were changed: the account keeps the key, and the scale here lives on under new ids. */
    fun copy(unit: ScaleUnit): SettledScale = copied(unit) { copy -> UnitChange(removed = unit.keys, put = copy.items) }

    /** As [copy], where a rubric that cannot be rewritten has to find a scale under the old key. */
    fun copyBesideAccount(unit: ScaleUnit, theirs: ScaleUnit): SettledScale = copied(unit) { copy ->
        UnitChange(removed = goingKeys(unit), put = (copy.items + theirs.items).toImmutableList())
    }

    /** A grade which this app cannot decode on the account stays: the rubric under the old key may need it, and nothing takes its place. */
    private fun goingKeys(unit: ScaleUnit) =
        unit.keys.filterNot { account.isMalformed(it) }.toImmutableList<RowKey>()

    private fun copied(unit: ScaleUnit, change: (ScaleUnit) -> UnitChange): SettledScale {
        val id = newId()
        val gradeIds = unit.grades.associate { it.id to newId() }.toImmutableMap()
        val grades = unit.grades.map { grade: SyncItem.Grade -> grade.copy(id = gradeIds.getValue(grade.id), scaleId = id) }
        val copy = ScaleUnit(unit.scale.copy(id = id), grades.toImmutableList())
        return SettledScale(change(copy), ScaleMove(unit.id, id, gradeIds))
    }
}
