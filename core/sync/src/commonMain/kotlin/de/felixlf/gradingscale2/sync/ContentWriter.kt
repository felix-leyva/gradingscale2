package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRowWriter
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * The one place where a pull writes an upserted row, for line 1 and for a merged rubric of line 3. A rubric takes along the
 * grades on criteria it no longer has: #113 sets the unsent ones aside here, before the write, because afterwards nobody can
 * find them.
 */
internal class ContentWriter(private val transaction: SyncTransaction) {
    /** False, and nothing written: the row has no place here ([LocalRowWriter.write]). */
    suspend fun write(item: SyncItem): Boolean = transaction.rowWriter.write(item)
}
