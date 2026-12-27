package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey

/** Which pending rows the next batch may take. */
internal data class BatchScope(
    /** Null: all. */
    val candidates: Set<RowKey>? = null,
    val maxRows: Int = BatchDraft.MAX_ROWS,
    val leftOut: Set<RowKey> = emptySet(),
    val closedGroups: Set<RowGroup> = emptySet(),
) {
    fun includes(key: RowKey): Boolean = key !in leftOut && (candidates == null || key in candidates)
}
