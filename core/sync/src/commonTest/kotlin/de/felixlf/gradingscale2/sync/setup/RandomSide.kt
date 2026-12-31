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

    /**
     * Whether this side has the example as the app brought it, and surely no evaluation with it: the only rubric that a
     * combination may drop or replace. Nobody can tell of an evaluation that this app cannot read. Not asked of the planner's
     * own rule, which these tests check.
     */
    val hasUntouchedExample: Boolean = rows.any { it is SyncItem.Rubric && isAsInstalled(it) } &&
        rows.none { it is SyncItem.Evaluation && (it.rubricId == ExampleFixtures.ID || it.key in newer || it.key in malformed) }

    /** [rows] without the untouched example. */
    val rowsOfTeacher: List<SyncItem> = if (hasUntouchedExample) rows.filterNot { it.key == ExampleFixtures.key } else rows

    private fun isAsInstalled(item: SyncItem.Rubric): Boolean = item.key !in newer && item.key !in malformed &&
        item.copy(sortKey = 0) in listOf(ExampleFixtures.german(), ExampleFixtures.english())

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
