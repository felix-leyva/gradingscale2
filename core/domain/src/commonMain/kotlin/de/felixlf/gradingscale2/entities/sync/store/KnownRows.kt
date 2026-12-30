package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey
import kotlinx.collections.immutable.ImmutableList

/** `sync_row`: what this device knows about the server's version of each row. */
interface KnownRows {
    suspend fun find(key: RowKey): KnownRow?

    /** Replaces what was known, [KnownRow.base] included. */
    suspend fun put(row: KnownRow)

    /**
     * Every row counts as new again (rev 0, which the server never has), but what an unsent change was based on stays: without
     * it a deletion is no change, and a rubric has no merge base (#117).
     */
    suspend fun forgetRevisions()

    /**
     * Rows of [forgetRevisions] which were not taken over since, deleted ones too. The server can still have them: ask
     * [ParkedRows] as well.
     */
    suspend fun withoutRevision(): ImmutableList<KnownRow>

    /** The server does not have the row, not even as deleted: from now on it is a new one. */
    suspend fun remove(key: RowKey)
}
