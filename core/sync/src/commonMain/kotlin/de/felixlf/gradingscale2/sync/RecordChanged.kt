package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Has the repaired rows [keys] sent, a removed one as a tombstone. Only those that differ from what the server is known to have,
 * so write the content and `sync_row` first: a mark without a change would wake the worker (#115) after every pull, for ever.
 */
internal suspend fun SyncTransaction.recordChanged(keys: List<RowKey>) {
    val changed = keys.filter {
        val change = RowChange.between(localRows.read(it), knownRows.find(it))
        change is RowChange.Upsert || change == RowChange.Delete
    }
    if (changed.isNotEmpty()) recorded { changed.forEach { changes.mark(it) } }
}
