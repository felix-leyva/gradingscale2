package de.felixlf.gradingscale2.oldapp

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver

internal class AndroidOldAppDatabaseSource(
    private val context: Context,
) : OldAppDatabaseSource {
    override fun exists(): Boolean = context.getDatabasePath(OLD_NAME).exists()

    /**
     * A copy, because opening a database can change it, and Android deletes a file it finds corrupt. The copy lies in the
     * databases folder, so it is in no backup either.
     */
    override suspend fun <T> withCopy(read: suspend (SqlDriver) -> T): T {
        context.deleteDatabase(COPY_NAME) // Left over if the app was ended while reading.
        try {
            copyDatabaseFiles(context.getDatabasePath(OLD_NAME), context.getDatabasePath(COPY_NAME))
            val driver = AndroidSqliteDriver(OldAppSchema, context, COPY_NAME)
            try {
                return read(driver)
            } finally {
                driver.close()
            }
        } finally {
            context.deleteDatabase(COPY_NAME)
        }
    }

    private companion object {
        const val OLD_NAME = "grade_in_scale_database"
        const val COPY_NAME = "old_app_import.db"
    }
}
