package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement

/** Fails every write whose statement contains [failOn], with a message that holds a name, as SQL messages can. */
internal class FailingDriver(
    private val delegate: SqlDriver,
    var failOn: String? = null,
) : SqlDriver by delegate {
    /** The text of every write, also of the failed ones. */
    val writes = mutableListOf<String>()

    /** Runs before each write with its place in [writes]; what it throws is the error of that write. */
    var onWrite: (index: Int, sql: String) -> Unit = { _, _ -> }

    override fun execute(
        identifier: Int?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<Long> {
        writes += sql
        onWrite(writes.lastIndex, sql)
        check(failOn?.let { it in sql } != true) { "disk full while writing Ana" }
        return delegate.execute(identifier, sql, parameters, binders)
    }
}
