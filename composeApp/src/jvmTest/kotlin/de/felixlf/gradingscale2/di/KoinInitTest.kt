package de.felixlf.gradingscale2.di

import io.github.aakira.napier.LogLevel
import io.github.aakira.napier.Napier
import org.koin.core.context.stopKoin
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

class KoinInitTest {
    @AfterTest
    fun tearDown() {
        stopKoin()
        Napier.takeLogarithm()
    }

    /** The app start is the only place that runs once per process; App() runs again with every new Activity. */
    @Test
    fun koinSetup_addsTheLogger() {
        Napier.takeLogarithm()
        koinSetup()
        assertTrue(Napier.isEnable(LogLevel.DEBUG, tag = null))
    }
}
