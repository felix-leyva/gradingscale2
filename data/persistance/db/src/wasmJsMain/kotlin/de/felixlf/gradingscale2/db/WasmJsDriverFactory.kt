package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteConfiguration
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteDatabaseType
import com.eygraber.sqldelight.androidx.driver.AndroidxSqliteDriver
import com.eygraber.sqldelight.androidx.driver.SqliteJournalMode
import com.eygraber.sqldelight.androidx.driver.opfs.OpfsMultiTabMode
import com.eygraber.sqldelight.androidx.driver.opfs.androidxSqliteOpfsDriver
import de.felixlf.gradingscale2.Database

/**
 * SQLite in the Origin Private File System. The driver creates and migrates the schema itself on the first query. Only
 * [OpfsMultiTabMode.Single] keeps the connection settings (the other modes reopen the database without them), so
 * [acquireDatabaseTabLock] must be held before a driver is created. Foreign keys are off by default in this driver and
 * the DAOs need them on.
 */
internal class WasmJsDriverFactory : DriverFactory {
    override fun createDriver(): SqlDriver = AndroidxSqliteDriver(
        driver = androidxSqliteOpfsDriver(multiTabMode = OpfsMultiTabMode.Single),
        databaseType = AndroidxSqliteDatabaseType.File(DATABASE_NAME),
        schema = Database.Schema,
        configuration = AndroidxSqliteConfiguration(
            isForeignKeyConstraintsEnabled = true,
            journalMode = SqliteJournalMode.Delete,
        ),
    )

    private companion object {
        const val DATABASE_NAME = "gradingscale.db"
    }
}
