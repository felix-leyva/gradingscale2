@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.BuildConfigs.ORGANIZATION
import de.felixlf.gradingscale2.BuildConfigs.PACKAGE_NAME
import net.harawata.appdirs.AppDirsFactory
import java.io.File
import java.nio.file.Files
import java.util.Properties

internal fun createJvmSqliteProperties(): Properties = Properties().apply {
    put("foreign_keys", "true")
    // The driver's 3 s are too short: a save waits while sync writes a whole page of server rows, and would fail.
    put("busy_timeout", "10000")
}

internal class JVMDriverFactory : DriverFactory {
    override fun createDriver(): SqlDriver {
        val dbDir = System.getProperty("gradingscale.db.dir")
            ?.takeIf { it.isNotBlank() }
            ?: AppDirsFactory.getInstance().getUserDataDir(PACKAGE_NAME, null, ORGANIZATION)
        val dbFile = File(dbDir, "gradingscale.db")
        dbFile.parentFile?.let { Files.createDirectories(it.toPath()) }
        return JdbcSqliteDriver(
            url = "jdbc:sqlite:${dbFile.absolutePath}",
            properties = createJvmSqliteProperties(),
        )
    }
}
