package de.felixlf.gradingscale2.webmigration

import de.felixlf.gradingscale2.damaged.DamagedDataKind
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** What is still to be copied, in stored order, and everything left out on the way there. */
internal data class LegacyFiltered<T>(
    val kept: ImmutableList<T>,
    val skipped: ImmutableList<LegacySkip> = persistentListOf(),
) {
    fun keepIf(kind: DamagedDataKind, reason: String, id: (T) -> String, predicate: (T) -> Boolean): LegacyFiltered<T> {
        val (accepted, refused) = kept.partition(predicate)
        return without(accepted, refused.map { LegacySkip(kind, id(it), reason) })
    }

    /** The first of a key wins: rows have one place per key. */
    fun keepFirstBy(kind: DamagedDataKind, id: (T) -> String, key: (T) -> Any): LegacyFiltered<T> {
        val later = kept.groupBy(key).values.flatMap { it.drop(1) }
        return without(kept.distinctBy(key), later.map { LegacySkip(kind, id(it), DUPLICATE) })
    }

    fun alsoSkipping(others: List<LegacySkip>): LegacyFiltered<T> = copy(skipped = (skipped + others).toImmutableList())

    private fun without(accepted: List<T>, refused: List<LegacySkip>): LegacyFiltered<T> =
        LegacyFiltered(accepted.toImmutableList(), (skipped + refused).toImmutableList())

    private companion object {
        const val DUPLICATE = "duplicate of an earlier item"
    }
}
