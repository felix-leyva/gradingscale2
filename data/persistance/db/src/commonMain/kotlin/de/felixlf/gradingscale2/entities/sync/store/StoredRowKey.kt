package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.collections.immutable.toImmutableList

/** A [RowKey] as the sync tables hold it: unused ids are `''`. */
internal data class StoredRowKey(
    val collection: String,
    val k1: String,
    val k2: String,
    val k3: String,
) {
    /** Throws for a collection this app does not know; only this app writes these tables, so that is a bug. */
    fun toRowKey(): RowKey {
        val type = SyncCollectionType.entries.first { it.wireName == collection }
        return RowKey(type, listOf(k1, k2, k3).take(type.keySize).toImmutableList())
    }

    companion object {
        fun of(key: RowKey) = StoredRowKey(
            collection = key.collection.wireName,
            k1 = key.components.first(),
            k2 = key.components.getOrElse(1) { "" },
            k3 = key.components.getOrElse(2) { "" },
        )
    }
}
