package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem

/**
 * One side of a generated sign-in: rows, the rubrics that are damaged here and the rows the account has deleted.
 * [unreadable] of the account's [rows] are there, but this app cannot read them.
 */
internal class RandomSide(
    val rows: List<SyncItem>,
    val damaged: List<StoredRubric> = emptyList(),
    val deleted: List<RowKey> = emptyList(),
    val unreadable: Set<RowKey> = emptySet(),
) {
    val readableRows: List<SyncItem> = rows.filterNot { it.key in unreadable }

    fun asLocal(): LocalContent = SetupFixtures.local(rows, damaged = damaged)

    fun asAccount(): AccountContent = AccountFixtures.account(
        rows.map { if (it.key in unreadable) unreadableRow(it) else it },
        deleted.map { AccountFixtures.tombstone(it) },
    )

    /** Of a newer app, or broken. */
    private fun unreadableRow(item: SyncItem) =
        if (item is SyncItem.Grade) {
            AccountFixtures.unreadable(
                item.key,
            )
        } else {
            AccountFixtures.alive(item, schema = item.key.collection.schema + 1)
        }
}
