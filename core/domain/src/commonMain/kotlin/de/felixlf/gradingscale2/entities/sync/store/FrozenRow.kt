package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey

/** What a batch says about one row: the [rev] it writes, and the [hash] of its content, null for a tombstone. */
data class FrozenRow(
    val key: RowKey,
    val rev: Long,
    val hash: String?,
)
