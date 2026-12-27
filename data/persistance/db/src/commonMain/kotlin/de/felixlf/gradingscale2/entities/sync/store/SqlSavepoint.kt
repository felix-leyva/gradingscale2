package de.felixlf.gradingscale2.entities.sync.store

import app.cash.sqldelight.db.SqlDriver
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.raise.catch

/** A part of the open transaction that can fail alone. SQLDelight has none: its nested transactions share one fate. */
internal class SqlSavepoint(private val driver: SqlDriver) {
    /**
     * `None`: the part was undone. Every platform has its own exceptions for a refused statement, so all count as one but a
     * cancellation and [FailedTransaction]. The three statements stand outside of [catch]: if SQLite ended the transaction by
     * itself (full disk), there is no savepoint left, and the whole transaction has to fail.
     */
    suspend fun <T> run(block: suspend () -> T): Option<T> {
        execute("SAVEPOINT $NAME")
        val result = catch({ Some(block()) }) { error: Throwable ->
            if (error is FailedTransaction) throw error
            None
        }
        if (result.isNone()) execute("ROLLBACK TO $NAME")
        execute("RELEASE $NAME")
        return result
    }

    private suspend fun execute(statement: String) {
        driver.execute(identifier = null, sql = statement, parameters = 0).await()
    }

    private companion object {
        const val NAME = "sync_row"
    }
}
