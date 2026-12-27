package de.felixlf.gradingscale2.entities.daos.localdata

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import de.felixlf.gradingscale2.db.hasTable

/**
 * Tells "the data of this account was removed" from "not yet", so that data made after a removal is never taken for the old
 * one. Written in the transaction that removes. Outside the SQLDelight schema, as the marker of the old app's import.
 */
internal class LocalDataRemovalMark(
    private val driver: SqlDriver,
) {
    suspend fun isSetFor(uid: String): Boolean = driver.hasTable(TABLE) && countOf(uid) > 0L

    /** Call it inside the transaction that removes the data. */
    suspend fun set(uid: String) {
        execute("CREATE TABLE IF NOT EXISTS $TABLE (only_row INTEGER PRIMARY KEY NOT NULL CHECK (only_row = 1), uid TEXT NOT NULL)")
        execute("DELETE FROM $TABLE")
        driver.execute(null, "INSERT INTO $TABLE VALUES (1, ?)", 1) { bindString(0, uid) }.await()
    }

    suspend fun clear() {
        if (driver.hasTable(TABLE)) execute("DELETE FROM $TABLE")
    }

    private suspend fun execute(sql: String) {
        driver.execute(null, sql, 0).await()
    }

    private suspend fun countOf(uid: String): Long = driver.executeQuery(
        identifier = null,
        sql = "SELECT COUNT(*) FROM $TABLE WHERE uid = ?",
        mapper = { cursor ->
            // Synchronous drivers close the cursor after the mapper, so only async ones may be awaited.
            when (val next = cursor.next()) {
                is QueryResult.Value -> QueryResult.Value(if (next.value) cursor.getLong(0) ?: 0L else 0L)
                is QueryResult.AsyncValue -> QueryResult.AsyncValue { if (next.await()) cursor.getLong(0) ?: 0L else 0L }
            }
        },
        parameters = 1,
    ) { bindString(0, uid) }.await()

    private companion object {
        const val TABLE = "account_data_removed"
    }
}
