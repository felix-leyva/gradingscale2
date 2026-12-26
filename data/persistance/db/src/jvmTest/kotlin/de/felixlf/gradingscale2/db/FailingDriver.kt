package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement

/** Fails every write whose statement contains [failOn], with a message that holds a name, as SQL messages can. */
internal class FailingDriver(
    private val delegate: SqlDriver,
    var failOn: String? = null,
) : SqlDriver by delegate {
    override fun execute(
        identifier: Int?,
        sql: String,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<Long> {
        check(failOn?.let { it in sql } != true) { "disk full while writing Ana" }
        return delegate.execute(identifier, sql, parameters, binders)
    }
}
