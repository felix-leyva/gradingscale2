package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow

/** Rows which the server checks by the same rules: if it takes one of them, a refusal of another one is about that row. */
internal data class RowGroup(
    val collection: SyncCollectionType,
    val isDeletion: Boolean,
) {
    /**
     * Stored with a row that was refused, but perhaps only because of wrong rules: it is tried again once the server has
     * taken a row of this group. Never rename one.
     */
    val provisionalCode: String = if (isDeletion) "REFUSED_DELETE" else "REFUSED_UPSERT"

    companion object {
        fun of(row: FrozenRow) = RowGroup(row.key.collection, isDeletion = row.hash == null)
    }
}
