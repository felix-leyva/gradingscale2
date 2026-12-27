package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem

/** One side of a generated sign-in: rows, the rubrics that are damaged here and the rows the account has deleted. */
internal class RandomSide(
    val rows: List<SyncItem>,
    val damaged: List<StoredRubric> = emptyList(),
    val deleted: List<RowKey> = emptyList(),
) {
    fun asLocal(): LocalContent = SetupFixtures.local(rows, damaged = damaged)

    fun asAccount(): AccountContent = AccountFixtures.account(rows, deleted.map { AccountFixtures.tombstone(it) })
}
