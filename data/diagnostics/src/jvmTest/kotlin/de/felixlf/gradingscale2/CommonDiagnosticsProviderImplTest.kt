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
    fun `the Android release is the one the Android SDK would name`() {
        assertTrue(Regex("""de\.felixlf\.gradingscale@\d+(\.\d+)*\+\d+""").matches(BuildConfig.ANDROID_RELEASE))
    }
}
