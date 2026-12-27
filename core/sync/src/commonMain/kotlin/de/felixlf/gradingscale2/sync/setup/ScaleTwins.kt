package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sharing.OwnScales
import de.felixlf.gradingscale2.entities.sharing.SharedScaleMatch
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap

/** Rule 10: the same scale under another key becomes one, the account's. */
internal class ScaleTwins(private val account: AccountContent, candidates: Collection<ScaleUnit>) {
    private val unpaired = Unpaired(candidates.toList())

    fun of(unit: ScaleUnit): SettledScale? {
        val mine = unit.model()?.takeUnless { account.hasUnreadableGrades } ?: return null
        val theirs = unpaired.take { free ->
            val models = free.mapNotNull { it.model() }.toImmutableList()
            val match = SharedScaleMatch.identicalScale(mine, OwnScales(models, persistentMapOf()))
            free.firstOrNull { it.id == match?.id }
        } ?: return null
        val gradeIds = mine.sortedGrades.map { it.uuid }
            .zip(checkNotNull(theirs.model()).sortedGrades.map { it.uuid })
            .toMap()
            .toImmutableMap()
        return SettledScale(UnitChange(removed = unit.keys, put = theirs.items), ScaleMove(unit.id, theirs.id, gradeIds))
    }
}
