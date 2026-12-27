package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey

/** The entity tables, one synced row at a time. */
interface LocalRows {
    suspend fun read(key: RowKey): LocalRow
}
