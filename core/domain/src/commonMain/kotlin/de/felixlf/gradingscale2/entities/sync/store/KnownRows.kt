package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey

/** `sync_row`: what this device knows about the server's version of each row. */
interface KnownRows {
    suspend fun find(key: RowKey): KnownRow?

    /** Replaces what was known, [KnownRow.base] included. */
    suspend fun put(row: KnownRow)
}
