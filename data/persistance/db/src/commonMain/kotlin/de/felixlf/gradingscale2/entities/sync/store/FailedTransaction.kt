package de.felixlf.gradingscale2.entities.sync.store

/** What the contract calls "fails the transaction". A type of its own, because [SqlSavepoint] must not take it for a refused row. */
internal class FailedTransaction(message: String) : IllegalStateException(message)

internal inline fun failTransactionUnless(condition: Boolean, message: () -> String) {
    if (!condition) throw FailedTransaction(message())
}
