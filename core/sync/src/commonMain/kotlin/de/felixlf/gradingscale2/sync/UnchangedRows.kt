package de.felixlf.gradingscale2.sync

import arrow.core.Either
import arrow.core.raise.either
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Drops pending changes that would send nothing, such as a rubric saved as it was. Needs no server, so that the number of
 * pending changes is right offline too (§4).
 */
internal class UnchangedRows(private val store: OwnStore) {
    /** Whether something is left to send. Not while a batch is in flight: `sync_row` is not current before it is settled. */
    suspend fun drop(): Either<PushResult, Boolean> = either {
        val pending = store.transaction { changes.pending() }.bind()
        pending.chunked(ROWS_PER_TRANSACTION).forEach { keys ->
            store.transaction { if (outbox.batch() == null) keys.forEach { dropIfUnchanged(it) } }.bind()
        }
        store.transaction { changes.pending() }.bind().isNotEmpty()
    }

    private suspend fun SyncTransaction.dropIfUnchanged(key: RowKey) {
        if (RowChange.between(localRows.read(key), knownRows.find(key)) == RowChange.Nothing) changes.drop(key)
    }

    private companion object {
        /** Other writes wait for each transaction. */
        const val ROWS_PER_TRANSACTION = 500
    }
}
