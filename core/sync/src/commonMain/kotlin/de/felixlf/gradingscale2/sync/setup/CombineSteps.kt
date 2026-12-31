package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Turns what becomes of the units into steps: what differs from [local] is written parents first, what is gone is removed
 * children first, and then what the account is known to have is recorded. A row that only stands elsewhere in its list becomes
 * the account's, here because the ids and references are final only after the settling.
 */
internal class CombineSteps(private val local: LocalContent, private val account: AccountContent) {
    fun of(changes: List<UnitChange>): ImmutableList<CombineStep> {
        val removed = changes.flatMap { it.removed }.toSet()
        val settled = local.rowsByKey.filterKeys { it !in removed } + changes.flatMap { it.put }.associateBy { it.key }
        val after = settled.mapValues { (_, item) -> atPlaceOfAccount(item) }
        val storedAfter = local.storedKeys.filter { it !in removed }.toSet() + after.keys
        return (writes(after) + removals(storedAfter) + knows(storedAfter, after, changes)).toImmutableList()
    }

    /**
     * Only so it is known: else this device would send its own over what another one changes before the first pull here.
     * [RubricSettling] does it for the rubrics, as one that cannot be rewritten must stay as it is.
     */
    private fun atPlaceOfAccount(mine: SyncItem): SyncItem {
        val theirs = account.item(mine.key)?.takeUnless { mine is SyncItem.Rubric } ?: return mine
        return if (mine.hasContentOf(theirs)) theirs else mine
    }

    private fun writes(after: Map<RowKey, SyncItem>): List<CombineStep> = after.values
        .filterNot { item -> local.rowsByKey[item.key]?.let { ContentHash.of(it) } == ContentHash.of(item) }
        .sortedBy { it.key.collection.ordinal }
        .map { CombineStep.Write(it) }

    private fun removals(storedAfter: Set<RowKey>): List<CombineStep> = local.storedKeys
        .filterNot { it in storedAfter }
        .sortedByDescending { it.collection.ordinal }
        .map { CombineStep.Remove(it) }

    /**
     * A row that is stored afterwards is recorded if the account deleted it, so that the next push brings it back, or if the
     * account has the same content, so that nothing is sent. [UnitChange.known] adds:
     *  - the account's rows of rule 5, also the grades removed here: the engine's repair then deletes those on the server,
     *    because every stored row is marked as changed and they are not;
     *  - the account's untouched example, if the one here is sent over it. It is stored, so nothing is deleted;
     *  - the tombstone of an untouched example that goes here too.
     *
     * Nothing else may be recorded as alive without being stored, or that repair would delete it
     * for all devices.
     */
    private fun knows(storedAfter: Set<RowKey>, after: Map<RowKey, SyncItem>, changes: List<UnitChange>): List<CombineStep> {
        val stored = storedAfter.filter { account.isDeleted(it) || isEqual(after[it], it) }
        return (stored + changes.flatMap { it.known })
            .distinct()
            .mapNotNull { account.knownRow(it) }
            .map { CombineStep.Know(it) }
    }

    private fun isEqual(mine: SyncItem?, key: RowKey): Boolean {
        val theirs = account.item(key) ?: return false
        return mine != null && ContentHash.of(mine) == ContentHash.of(theirs)
    }
}
