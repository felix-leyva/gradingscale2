package de.felixlf.gradingscale2.webmigration

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

/**
 * The "already copied" mark. The table is outside the SQLDelight schema, because only web databases have it, and is
 * created in the transaction that copies the rows: it exists exactly when the copy was committed.
 */
internal class LegacyMigrationMarker(
    private val driver: SqlDriver,
) {
    suspend fun isSet(): Boolean = driver.executeQuery(
        identifier = null,
        sql = "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = '$TABLE'",
        mapper = { cursor ->
            // Synchronous drivers close the cursor after the mapper, so only async ones may be awaited.
            when (val next = cursor.next()) {
                is QueryResult.Value -> QueryResult.Value(if (next.value) cursor.getLong(0) ?: 0L else 0L)
                is QueryResult.AsyncValue -> QueryResult.AsyncValue { if (next.await()) cursor.getLong(0) ?: 0L else 0L }
            }
        },
        parameters = 0,
    ).await() > 0L

    /** Call inside the transaction that writes [rows]. */
    suspend fun set(rows: LegacyWebRows, text: LegacyWebText) {
        driver.execute(
            identifier = null,
            sql = "CREATE TABLE $TABLE (id INTEGER PRIMARY KEY NOT NULL, skipped_items INTEGER NOT NULL, " +
                "damaged_items INTEGER NOT NULL, grade_scales_print TEXT, weighted_grades_print TEXT, rubrics_print TEXT)",
            parameters = 0,
        ).await()
        driver.execute(identifier = null, sql = "INSERT INTO $TABLE VALUES (1, ?, ?, ?, ?, ?)", parameters = 5) {
            bindLong(0, rows.skippedItems.toLong())
            bindLong(1, rows.damagedItems.toLong())
            bindString(2, text.gradeScales?.let(LegacyTextPrint::of))
            bindString(3, text.weightedGrades?.let(LegacyTextPrint::of))
            bindString(4, text.rubrics?.let(LegacyTextPrint::of))
        }.await()
    }

    private companion object {
        const val TABLE = "web_storage_migration"
    }
}
