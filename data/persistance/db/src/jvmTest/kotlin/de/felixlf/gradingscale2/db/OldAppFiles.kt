package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.oldapp.OldAppDatabaseSource
import java.io.File
import java.nio.file.Files
import java.sql.Connection
import java.sql.DriverManager

/** The old app's database file, starting as the one it shipped (`resources/oldapp`), and a source that reads a copy. */
internal class OldAppFiles : OldAppDatabaseSource, AutoCloseable {
    private val directory: File = Files.createTempDirectory("old-app").toFile()
    val database = File(directory, "grade_in_scale_database")
    private val log = File(database.path + "-wal")
    private var writer: Connection? = null

    fun install() = apply {
        database.writeBytes(checkNotNull(javaClass.getResourceAsStream("/oldapp/grade_in_scale_database")).readBytes())
    }

    /**
     * Writes as the old app did, in write-ahead mode and without a checkpoint. The connection stays open, so that the
     * changes are only in the log, as after the app was ended. A JDBC connection of its own: the SQLDelight driver closes
     * a file's connection after each statement, which would checkpoint.
     */
    fun edit(vararg statements: String) = apply {
        val connection = writer ?: DriverManager.getConnection("jdbc:sqlite:${database.path}").also {
            writer = it
            it.createStatement().use { statement ->
                statement.execute("PRAGMA journal_mode = WAL")
                statement.execute("PRAGMA wal_autocheckpoint = 0")
            }
        }
        connection.createStatement().use { statement -> statements.forEach { statement.execute(it) } }
    }

    /** The ids of every scale and grade, after an [edit]. */
    fun ids(): Set<String> = checkNotNull(writer).createStatement().use { statement ->
        statement.executeQuery("SELECT id FROM GradeScale UNION SELECT id FROM Grade").use { rows ->
            generateSequence { if (rows.next()) rows.getString(1) else null }.toSet()
        }
    }

    fun contents(): List<List<Byte>> = listOf(database, log).filter { it.exists() }.map { it.readBytes().toList() }

    override fun exists(): Boolean = database.exists()

    override suspend fun <T> withCopy(read: suspend (SqlDriver) -> T): T {
        val copy = File(Files.createTempDirectory(directory.toPath(), "copy").toFile(), "copy.db")
        database.copyTo(copy)
        if (log.exists()) log.copyTo(File(copy.path + "-wal"))
        val driver = JdbcSqliteDriver("jdbc:sqlite:${copy.path}")
        return try {
            read(driver)
        } finally {
            driver.close()
        }
    }

    override fun close() {
        writer?.close()
        directory.deleteRecursively()
    }
}
