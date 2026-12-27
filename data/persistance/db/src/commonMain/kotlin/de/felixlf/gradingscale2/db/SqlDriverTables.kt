package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

/** For the marker tables that are outside the SQLDelight schema, so no generated query knows them. */
internal suspend fun SqlDriver.hasTable(name: String): Boolean = executeQuery(
    identifier = null,
    sql = "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = '$name'",
    mapper = { cursor ->
        // Synchronous drivers close the cursor after the mapper, so only async ones may be awaited.
        when (val next = cursor.next()) {
            is QueryResult.Value -> QueryResult.Value(if (next.value) cursor.getLong(0) ?: 0L else 0L)
            is QueryResult.AsyncValue -> QueryResult.AsyncValue { if (next.await()) cursor.getLong(0) ?: 0L else 0L }
        }
    },
    parameters = 0,
).await() > 0L
