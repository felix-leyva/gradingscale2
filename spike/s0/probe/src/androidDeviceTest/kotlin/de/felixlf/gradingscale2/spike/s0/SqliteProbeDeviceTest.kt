package de.felixlf.gradingscale2.spike.s0

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.DriverFactory
import de.felixlf.gradingscale2.dbModule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.koinApplication

class SqliteProbeDeviceTest {
    @Test
    fun sqlite() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase("gradingscale.db")
        val application = koinApplication {
            androidContext(context)
            modules(dbModule)
        }
        val driver = application.koin.get<DriverFactory>().createDriver()
        try {
            DatabaseSchemaInitializer(driver).initSchema()
            val results = probeSqlite(driver)
            results.forEach { Log.i("S0", it.toString()) }
            assertEquals(emptyList<CheckResult>(), results.filterNot { it.passed })
        } finally {
            driver.close()
            application.close()
        }
    }
}
