package de.felixlf.gradingscale2.entities.sync

import kotlinx.collections.immutable.ImmutableList

/** Which synced row is meant, with the raw local ids. [RowKeyCodec] turns it into the server key. */
data class RowKey(
    val collection: SyncCollectionType,
    val components: ImmutableList<String>,
) {
    init {
        require(components.size == collection.keySize) { "${collection.wireName} keys have ${collection.keySize} ids" }
    }
}
