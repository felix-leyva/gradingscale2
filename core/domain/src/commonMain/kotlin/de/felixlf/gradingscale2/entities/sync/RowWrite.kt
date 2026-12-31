package de.felixlf.gradingscale2.entities.sync

import kotlinx.serialization.json.JsonObject

/** One row of a batch. [rev] is the server's rev plus one. Plain classes: the rows hold names. */
sealed interface RowWrite {
    val key: String
    val rev: Long

    /** Writes field paths, so that fields which only a newer app knows survive (§6.3). */
    class Upsert(val row: WireRow, override val rev: Long) : RowWrite {
        override val key: String = row.key
    }

    /**
     * Replaces the whole row with the envelope, so that names and grades leave the server. [keptContent] is only for a row
     * that may have to come back (§7.2, [SyncBase.isKept]): the whole `v` that [SyncRowEncoder] writes, or it cannot be read back.
     */
    class Tombstone(
        override val key: String,
        val collection: SyncCollectionType,
        override val rev: Long,
        val keptContent: JsonObject? = null,
    ) : RowWrite {
        init {
            require(keptContent == null || SyncBase.isKept(collection)) { "A tombstone of $collection has no content" }
        }
    }
}
