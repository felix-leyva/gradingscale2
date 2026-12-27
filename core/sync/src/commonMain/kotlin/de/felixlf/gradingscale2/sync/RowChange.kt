package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow

/**
 * The table of §4 (sync/sync-engine-architecture.md in gradingscale2design). The one answer to "does this row differ from
 * the server?", for sending and for "dirty" (§7.1): a row is dirty if it has an unsent entry and its change is [Upsert] or
 * [Delete].
 */
sealed interface RowChange {
    /** Not a data class: [item] holds names. */
    class Upsert(val item: SyncItem, val hash: String) : RowChange

    data object Delete : RowChange

    data object Nothing : RowChange

    /** Never sent, and not dirty: the server's copy may repair the row. */
    data object Damaged : RowChange

    companion object {
        fun between(local: LocalRow, known: KnownRow?): RowChange = when (local) {
            is LocalRow.Present -> ofPresent(local.item, known)
            LocalRow.Gone -> if (known == null || known.isDeleted) Nothing else Delete
            LocalRow.Damaged -> Damaged
        }

        private fun ofPresent(item: SyncItem, known: KnownRow?): RowChange {
            val hash = ContentHash.of(item)
            val isOnServer = known != null && !known.isDeleted && known.hash == hash
            return if (isOnServer) Nothing else Upsert(item, hash)
        }
    }
}
