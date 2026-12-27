package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement

/** Fails every read whose statement contains [failOn], as a damaged page in the database file would. */
internal class FailingQueryDriver(
    private val delegate: SqlDriver,
    var failOn: String? = null,
) : SqlDriver by delegate {
    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<R> {
        check(failOn?.let { it in sql } != true) { "cannot read the row of Ana" }
        return delegate.executeQuery(identifier, sql, mapper, parameters, binders)
    }
}
