package de.felixlf.gradingscale2.spike.s0

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

suspend fun SqlDriver.run(sql: String) {
    execute(null, sql, 0).await()
}

/** First column of every row, through the driver the app uses (all three probed drivers are synchronous). */
suspend fun SqlDriver.strings(sql: String): List<String> = executeQuery(
    identifier = null,
    sql = sql,
    mapper = { cursor ->
        val values = mutableListOf<String>()
        while (cursor.next().value) values += cursor.getString(0).orEmpty()
        QueryResult.Value(values.toList())
    },
    parameters = 0,
).await()

suspend fun SqlDriver.single(sql: String): String = strings(sql).single()
