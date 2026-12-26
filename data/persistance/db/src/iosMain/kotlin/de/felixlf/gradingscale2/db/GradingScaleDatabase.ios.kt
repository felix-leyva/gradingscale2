@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2.db

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import co.touchlab.sqliter.DatabaseFileContext
import de.felixlf.gradingscale2.Database
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSLog
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey

private const val DATABASE_NAME = "gradingscale.db"

internal class IOSDriverFactory : DriverFactory {
    override fun createDriver(): SqlDriver {
        excludeDatabaseDirectoryFromBackup()
        return NativeSqliteDriver(
            schema = Database.Schema.synchronous(),
            name = DATABASE_NAME,
            onConfiguration = { config ->
                config.copy(
                    extendedConfig = config.extendedConfig.copy(foreignKeyConstraints = true),
                )
            },
        )
    }
}

/**
 * Keeps student data out of the iCloud and computer backups of the device. The directory is marked, not the
 * database file: SQLite recreates its -wal and -shm files, which would lose a mark of their own.
 */
@OptIn(ExperimentalForeignApi::class)
private fun excludeDatabaseDirectoryFromBackup() {
    // Asking the driver for the path keeps us on its directory, and creates it on a fresh install.
    val databasePath = DatabaseFileContext.databasePath(DATABASE_NAME, null)
    val directory = NSURL.fileURLWithPath(databasePath.substringBeforeLast('/'), isDirectory = true)
    val excluded = directory.setResourceValue(
        value = NSNumber(bool = true),
        forKey = NSURLIsExcludedFromBackupKey,
        error = null,
    )
    if (!excluded) NSLog("GradingScale: could not exclude the database from backup")
}
