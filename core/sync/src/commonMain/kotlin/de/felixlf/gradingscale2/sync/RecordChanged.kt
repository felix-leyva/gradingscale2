package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Has the repaired rows [keys] sent. Only those that differ from what the server is known to have, so write the content and
 * `sync_row` first: a mark without a change would wake the worker (#115) after every pull, for ever.
 */
internal suspend fun SyncTransaction.recordChanged(keys: List<RowKey>) {
    val changed = keys.filter { RowChange.between(localRows.read(it), knownRows.find(it)) is RowChange.Upsert }
    if (changed.isNotEmpty()) recorded { changed.forEach { changes.mark(it) } }
}
