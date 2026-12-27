package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement

/** Records for every read whether it ran inside a transaction, which is what makes several reads one snapshot. */
internal class TransactionRecordingDriver(
    private val delegate: SqlDriver,
) : SqlDriver by delegate {
    val readsInTransaction = mutableListOf<Boolean>()

    override fun <R> executeQuery(
        identifier: Int?,
        sql: String,
        mapper: (SqlCursor) -> QueryResult<R>,
        parameters: Int,
        binders: (SqlPreparedStatement.() -> Unit)?,
    ): QueryResult<R> {
        readsInTransaction += delegate.currentTransaction() != null
        return delegate.executeQuery(identifier, sql, mapper, parameters, binders)
    }
}
