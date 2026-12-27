package de.felixlf.gradingscale2.db

import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

/** Runs [beforeNextTransaction] once, right before the next transaction opens: a write that gets in just ahead of it. */
internal class BeforeTransactionDriver(
    private val delegate: SqlDriver,
    var beforeNextTransaction: (() -> Unit)? = null,
) : SqlDriver by delegate {
    override fun newTransaction(): QueryResult<Transacter.Transaction> {
        beforeNextTransaction?.also { beforeNextTransaction = null }?.invoke()
        return delegate.newTransaction()
    }
}
