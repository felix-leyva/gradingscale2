package de.felixlf.gradingscale2.oldapp

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.localdata.OldDataCopies
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class AndroidOldAppDatabaseSource(
    private val context: Context,
) : OldAppDatabaseSource, OldDataCopies {
    /** A removal waits for a running read, or that could leave its copy behind. */
    private val files = Mutex()

    override fun exists(): Boolean = context.getDatabasePath(OLD_NAME).exists()

    override fun hasOldAppDatabase(): Boolean = exists()

    /**
     * A copy, because opening a database can change it, and Android deletes a file it finds corrupt. The copy lies in the
     * databases folder, so it is in no backup either.
     */
    override suspend fun <T> withCopy(read: suspend (SqlDriver) -> T): T = files.withLock {
        context.deleteDatabase(COPY_NAME) // Left over if the app was ended while reading.
        try {
            copyDatabaseFiles(context.getDatabasePath(OLD_NAME), context.getDatabasePath(COPY_NAME))
            val driver = AndroidSqliteDriver(OldAppSchema, context, COPY_NAME)
            try {
                read(driver)
            } finally {
                driver.close()
            }
        } finally {
            context.deleteDatabase(COPY_NAME)
        }
    }

    /** The copy too: it stays behind if the app was ended while reading. */
    override suspend fun remove(): Option<Unit> = Option.catch {
        files.withLock {
            val left = listOf(OLD_NAME, COPY_NAME).filterNot { removeDatabaseFiles(context.getDatabasePath(it)) }
            check(left.isEmpty()) { "Files of the previous app could not be removed" }
        }
    }

    private companion object {
        const val OLD_NAME = "grade_in_scale_database"
        const val COPY_NAME = "old_app_import.db"
    }
}
