package de.felixlf.gradingscale2.spike.s0

import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.DriverFactory
import de.felixlf.gradingscale2.dbModule
import kotlinx.coroutines.runBlocking
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals

class SqliteProbeIosTest {
    @Test
    fun sqlite() = runBlocking {
        val application = koinApplication { modules(dbModule) }
        val driver = application.koin.get<DriverFactory>().createDriver()
        try {
            DatabaseSchemaInitializer(driver).initSchema()
            val results = probeSqlite(driver)
            results.forEach(::println)
            assertEquals(emptyList(), results.filterNot { it.passed })
        } finally {
            driver.close()
            application.close()
        }
    }
}
