package de.felixlf.gradingscale2

import GradingScale2.data.diagnostics.BuildConfig
import io.sentry.kotlin.multiplatform.SentryOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CommonDiagnosticsProviderImplTest {
    private val sut = CommonDiagnosticsProviderImpl()

    @Test
    fun `the options name the release of the desktop app`() {
        val options = SentryOptions().also(sut::configure)

        assertEquals(BuildConfig.DESKTOP_RELEASE, options.release)
        assertTrue(Regex("""grading-scale@\d+(\.\d+)+""").matches(BuildConfig.DESKTOP_RELEASE))
    }

    @Test
    fun `the options name the environment of the build`() {
        val options = SentryOptions().also(sut::configure)

        assertEquals(sentryEnvironment(BuildConfigs.IS_DEVELOPMENT), options.environment)
        assertEquals("development", sentryEnvironment(isDevelopment = true))
        assertEquals("production", sentryEnvironment(isDevelopment = false))
    }

    @Test
    fun `without an address to report to nothing starts`() {
        val started = mutableListOf<String>()

        listOf("", "  ", "https://a@b.invalid/1").forEach { dsn -> sut.initDiagnostics(dsn) { started += dsn } }

        assertEquals(listOf("https://a@b.invalid/1"), started)
    }

    @Test
    fun `the Android release is the one the Android SDK would name`() {
        assertTrue(Regex("""de\.felixlf\.gradingscale@\d+(\.\d+)*\+\d+""").matches(BuildConfig.ANDROID_RELEASE))
    }
}
