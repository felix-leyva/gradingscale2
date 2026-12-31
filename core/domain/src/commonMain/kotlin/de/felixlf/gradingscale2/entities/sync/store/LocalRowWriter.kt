package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList

/**
 * Writes rows as they are on the server, past the DAOs: their rules (roster sync, new sort key, "class is in use") are
 * for the teacher's own changes and would turn a taken-over row into a local one. Call it with capture off and inside
 * [SyncTransaction.savepoint]: what SQLite refuses is thrown, and only the savepoint undoes the statements before it.
 */
interface LocalRowWriter {
    /**
     * UPDATE, else INSERT, of every synced column, `sort_key` and `source_share_id` included. A rubric as a whole: criteria
     * it no longer has, or that are no longer leaves, lose their grades. An evaluation that gets another rubric loses
     * its grades on the old one. Afterwards [LocalRows.read] gives content with the same hash; otherwise the row would look
     * changed here and be sent back for ever.
     *
     * False, and nothing written: a grade whose criterion is missing or no longer a leaf of the evaluation's rubric, which
     * no foreign key sees, or whose evaluation or roster row is missing.
     */
    suspend fun write(item: SyncItem): Boolean

    /**
     * The stored grades that [write] of [rubric] deletes, in the order of their keys. They come from the tables, so also if the
     * stored rubric is damaged. Ask before [write]: afterwards nobody knows them.
     */
    suspend fun gradesLostBy(rubric: SyncItem.Rubric): ImmutableList<SyncItem.CriterionGrade>

    /** The same for an evaluation that gets another rubric: its grades on criteria of any rubric but the new one. */
    suspend fun gradesLostBy(evaluation: SyncItem.Evaluation): ImmutableList<SyncItem.CriterionGrade>

    /**
     * The row and everything below it, child first, each table named: SQLDelight does not report a two-step cascade. Does
     * nothing if the row is not stored.
     */
    suspend fun delete(key: RowKey)

    /**
     * Stored rows that [delete] would take along and that have a `PENDING` or `FAILED` entry, in no order. Ask before
     * [delete]: afterwards nobody knows them. A child that is already deleted here is not among them.
     */
    suspend fun unsentBelow(key: RowKey): ImmutableList<RowKey>

    /**
     * Whether other rows still need this one, so that it must outlive its tombstone: a stored class or rubric with
     * evaluations, or a stored roster row with grades. False for every other row, a scale too: its levels are copied first.
     */
    suspend fun isInUse(key: RowKey): Boolean
}
