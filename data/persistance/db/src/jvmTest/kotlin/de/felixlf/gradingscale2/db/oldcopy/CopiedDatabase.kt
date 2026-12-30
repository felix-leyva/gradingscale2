package de.felixlf.gradingscale2.db.oldcopy

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import java.nio.file.Files
import java.util.Properties
import kotlin.io.path.deleteIfExists

/** The database of this device on another one, as a file that was copied. [name] is that of the new device. */
internal suspend fun SyncWorld.copiedTo(name: String, isMarkerCopied: Boolean, dispatchers: DispatcherProvider? = null): SyncWorld {
    val file = Files.createTempFile("old-copy", ".db")
    file.deleteIfExists()
    driver.sql("VACUUM INTO '$file'")
    file.toFile().deleteOnExit()
    val copiedDriver = JdbcSqliteDriver("jdbc:sqlite:$file", Properties().apply { put("foreign_keys", "true") })
    val copy = if (dispatchers == null) {
        SyncWorld.reopen(copiedDriver, server, name)
    } else {
        SyncWorld.reopen(copiedDriver, server, name, dispatchers)
    }
    if (isMarkerCopied) copy.installation = installation
    return copy
}
