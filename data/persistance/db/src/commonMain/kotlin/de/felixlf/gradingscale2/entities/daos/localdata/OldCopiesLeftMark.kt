package de.felixlf.gradingscale2.entities.daos.localdata

import app.cash.sqldelight.db.SqlDriver
import de.felixlf.gradingscale2.db.hasTable

/**
 * "A sign-out removed the data, and the copies of earlier versions may still be there", so that a stop of the app or a failure
 * does not leave them for good. Apart from [LocalDataRemovalMark], which stands for the deletion of one account. A table
 * outside of the SQLDelight schema, as that one.
 */
internal class OldCopiesLeftMark(
    private val driver: SqlDriver,
) {
    suspend fun isSet(): Boolean = driver.hasTable(TABLE)

    /** Call it inside the transaction that removes the data. */
    suspend fun set() = execute("CREATE TABLE IF NOT EXISTS $TABLE (id INTEGER PRIMARY KEY NOT NULL)")

    suspend fun clear() = execute("DROP TABLE IF EXISTS $TABLE")

    private suspend fun execute(sql: String) {
        driver.execute(null, sql, 0).await()
    }

    private companion object {
        const val TABLE = "signed_out_old_copies"
    }
}
