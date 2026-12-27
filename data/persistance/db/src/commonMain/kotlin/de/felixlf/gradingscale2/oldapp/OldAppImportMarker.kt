package de.felixlf.gradingscale2.oldapp

import app.cash.sqldelight.db.SqlDriver
import de.felixlf.gradingscale2.db.hasTable

/** "Never import the replaced app's data (again)". A table outside the SQLDelight schema, as the web copy's marker. */
internal class OldAppImportMarker(
    private val driver: SqlDriver,
) {
    suspend fun isSet(): Boolean = driver.hasTable(TABLE)

    /**
     * Call it inside the transaction that imports. Fails if the marker is there: then the data was removed while the import
     * was reading, and the import must be undone.
     */
    suspend fun setByImport() = create("CREATE TABLE $TABLE")

    /** Call it inside the transaction that removes all data, or an import that never succeeded could bring old data back. */
    suspend fun setByRemoval() = create("CREATE TABLE IF NOT EXISTS $TABLE")

    private suspend fun create(statement: String) {
        driver.execute(null, "$statement (id INTEGER PRIMARY KEY NOT NULL)", 0).await()
    }

    private companion object {
        const val TABLE = "old_app_import"
    }
}
