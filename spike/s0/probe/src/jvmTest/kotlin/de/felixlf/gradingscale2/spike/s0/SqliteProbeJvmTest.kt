package de.felixlf.gradingscale2.spike.s0

import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.DriverFactory
import de.felixlf.gradingscale2.dbModule
import kotlinx.coroutines.runBlocking
import org.koin.dsl.koinApplication
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SqliteProbeJvmTest {
    @Test
    fun sqlite() = runBlocking {
        val directory = Files.createTempDirectory("s0-sqlite")
        System.setProperty(DB_DIRECTORY, directory.toString())
        requireThrowawayDatabase()
        val application = koinApplication { modules(dbModule) }
        val driver = application.koin.get<DriverFactory>().createDriver()
        try {
            DatabaseSchemaInitializer(driver).initSchema()
            assertTrue(Files.exists(directory.resolve("gradingscale.db")), "the driver opened another file")
            val results = probeSqlite(driver)
            results.forEach(::println)
            assertEquals(emptyList(), results.filterNot { it.passed })
        } finally {
            driver.close()
            application.close()
            directory.toFile().deleteRecursively()
        }
    }

    /** The factory opens the owner's real database when the property is unset: fail before that. */
    private fun requireThrowawayDatabase() {
        val directory = System.getProperty(DB_DIRECTORY)
        check(!directory.isNullOrBlank() && Path.of(directory).startsWith(Path.of(System.getProperty("java.io.tmpdir")))) {
            "Refusing to open a database outside the temporary directory"
        }
    }

    private companion object {
        const val DB_DIRECTORY = "gradingscale.db.dir"
    }
}
