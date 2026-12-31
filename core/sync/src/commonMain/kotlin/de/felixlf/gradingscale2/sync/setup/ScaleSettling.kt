package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.examples.ExampleRubricId
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Rules 1 to 6, 9 and 10 for the scales, which are settled first. A scale here never gets a grade, or loses or changes one,
 * by what the account has: the results of its rubrics would change without a word. So any difference makes a copy, also one
 * in a row of a newer schema ([AccountContent.appliedItem]).
 *
 * The untouched example is no such rubric: no evaluation depends on it ([ShippedContent]), so it makes no scale the teacher's.
 */
internal class ScaleSettling(
    private val local: LocalContent,
    private val account: AccountContent,
    private val shipped: ShippedContent,
    private val copies: ScaleCopies,
) {
    private val localScales = ScaleUnit.of(local.rows)
    private val accountScales = ScaleUnit.of(account.appliedItems).associateBy { it.id }
    private val accountGrades = account.appliedItems.filterIsInstance<SyncItem.Grade>().groupBy { it.scaleId }
    private val usedHere = local.storedRubrics
        .filterNot { it.id == ExampleRubricId.PREINSTALLED && shipped.hasUntouchedExample(local) }
        .map { it.gradeScaleId }
        .toSet()
    private val usedOnAccount = account.items.filterIsInstance<SyncItem.Rubric>()
        .filterNot { it.key == ShippedContent.EXAMPLE && shipped.hasUntouchedExample(account) }
        .map { it.rubric.gradeScaleId }
        .toSet()
    private val twins = ScaleTwins(
        account,
        candidates = (accountScales - localScales.map { it.id }.toSet()).values.filter { isReadable(it) },
    )

    fun settle(): ImmutableList<SettledScale> = localScales
        .map { if (shipped.builtIns.isUntouched(it)) settleUntouched(it) else settleOwn(it) }
        .toImmutableList()

    /**
     * Rules 1 to 3. A rubric makes the scale the teacher's own: another version would change its results without a word.
     * Without one the account decides, also with a scale that cannot be read: what stayed here would be written over it.
     */
    private fun settleUntouched(unit: ScaleUnit): SettledScale {
        val theirs = accountScales[unit.id]
        return when {
            unit.id in usedHere -> settleOwn(unit)
            theirs != null -> copies.takeAccount(unit, theirs)
            !account.hasRows -> keep()
            else -> remove(unit)
        }
    }

    private fun settleOwn(unit: ScaleUnit): SettledScale {
        val theirs = accountScales[unit.id]
        return when {
            theirs != null -> settleBoth(unit, theirs)
            account.isUnreadable(unit.scale.key) -> settleUnderUnreadable(unit)
            unit.id in local.pinnedScaleIds -> keep()
            hasOtherGradesOnAccount(unit) -> copies.copy(unit)
            account.isDeleted(unit.scale.key) -> keep()
            else -> twins.of(unit) ?: keep()
        }
    }

    private fun settleBoth(unit: ScaleUnit, theirs: ScaleUnit): SettledScale {
        val isPinned = unit.id in local.pinnedScaleIds
        return when {
            unit.content(ignoring = malformedKeys(unit)) == theirs.content() -> keep()
            isSurelyUntouched(theirs) && isSurelyUnusedOnAccount(unit.id) -> keep(known = theirs.keys)
            isPinned -> copies.copyBesideAccount(unit, theirs)
            else -> copies.copy(unit)
        }
    }

    private fun isReadable(theirs: ScaleUnit): Boolean = theirs.keys.none { account.isUnreadable(it) }

    /** Rule 5 writes over the account's scale: a grade that a teacher added there must not be overlooked. */
    private fun isSurelyUntouched(theirs: ScaleUnit): Boolean =
        isReadable(theirs) && shipped.builtIns.isUntouched(theirs) && !account.mayHideGrades

    /** Nobody can tell whether these differ. */
    private fun malformedKeys(unit: ScaleUnit): Set<RowKey> = unit.keys.filter { account.isMalformed(it) }.toSet()

    /** Rule 5 changes and deletes grades on the server, which must not reach the evaluations of a rubric there. */
    private fun isSurelyUnusedOnAccount(scaleId: String): Boolean = scaleId !in usedOnAccount && !account.mayHideRubrics

    /**
     * The account's scale cannot be decoded, but its grades may be. They meet the grades here under this key: one that only
     * one side has would join the other's scale, and one that differs would be overwritten. So the scale here moves away; a
     * pinned one cannot, as nothing could take its place.
     */
    private fun settleUnderUnreadable(unit: ScaleUnit): SettledScale {
        val theirs = accountGrades[unit.id].orEmpty().map { GradeContent.of(it) }.toSet()
        val isSame = unit.content(ignoring = malformedKeys(unit)).grades == theirs
        return if (isSame || unit.id in local.pinnedScaleIds) keep() else copies.copy(unit)
    }

    /**
     * Grades left behind below a scale that is gone there: one more would join the scale that stays here, and one that
     * differs would be written over. One that only this device has is no difference, or a scale which the account deleted
     * would not come back under its key.
     */
    private fun hasOtherGradesOnAccount(unit: ScaleUnit): Boolean {
        val mine = unit.content().grades
        return accountGrades[unit.id].orEmpty().any { GradeContent.of(it) !in mine }
    }

    private fun keep(known: List<RowKey> = emptyList()): SettledScale =
        SettledScale(UnitChange(known = known.toImmutableList()))

    private fun remove(unit: ScaleUnit): SettledScale = SettledScale(UnitChange(removed = unit.keys))
}
