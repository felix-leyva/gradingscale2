package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.StoredRubric

/**
 * One side of a generated sign-in: rows, the rubrics that are damaged here and the rows the account has deleted.
 * [newer] and [malformed] of the account's [rows] are there, but written by a newer app or impossible to decode.
 */
internal class RandomSide(
    val rows: List<SyncItem>,
    val damaged: List<StoredRubric> = emptyList(),
    val deleted: List<RowKey> = emptyList(),
    val newer: Set<RowKey> = emptySet(),
    val malformed: Set<RowKey> = emptySet(),
) {
    /** What the engine can write on this device. */
    val appliedRows: List<SyncItem> = rows.filterNot { it.key in malformed }

    fun asLocal(): LocalContent = SetupFixtures.local(rows, damaged = damaged)

    fun asAccount(): AccountContent = AccountFixtures.account(
        rows.map { rowOf(it) },
        deleted.map { AccountFixtures.tombstone(it) },
    )

    private fun rowOf(item: SyncItem): Any = when (item.key) {
        in malformed -> AccountFixtures.unreadable(item.key)
        in newer -> AccountFixtures.newer(item)
        else -> item
    }
}
