package de.felixlf.gradingscale2.entities.sync.store

import arrow.core.Option
import de.felixlf.gradingscale2.SyncStoreQueries
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.withContext

/** The parts throw when the contract says "fails the transaction"; here every throw but a cancellation becomes `None`. */
internal class SqlSyncStore(
    private val queries: SyncStoreQueries,
    private val transaction: SqlSyncTransaction,
    private val dispatcherProvider: DispatcherProvider,
) : SyncStore {
    override suspend fun <T> transaction(block: suspend SyncTransaction.() -> T): Option<T> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                var committed = false
                val result = queries.transactionWithResult {
                    afterCommit { committed = true }
                    transaction.block()
                }
                // A nested transaction that threw rolls this one back without an error of its own.
                check(committed) { "the transaction was rolled back" }
                result
            }
        }
}
