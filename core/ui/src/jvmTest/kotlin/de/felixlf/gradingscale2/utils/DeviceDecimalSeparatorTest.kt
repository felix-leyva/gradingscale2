package de.felixlf.gradingscale2.utils

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class DeviceDecimalSeparatorTest {
    @Test
    fun onUnix_theNumberFormatVariable_winsOverTheLanguage() {
        val environment = mapOf("LANG" to "en_US.UTF-8", "LC_NUMERIC" to "de_DE.UTF-8")

        assertEquals(',', separator("Linux", environment, Locale.US))
        assertEquals(',', separator("FreeBSD", environment, Locale.US))
    }

    @Test
    fun onWindowsAndMacOs_javaDecides() {
        val environment = mapOf("LC_ALL" to "de_DE.UTF-8")

        assertEquals('.', separator("Windows 11", environment, Locale.US))
        assertEquals('.', separator("Mac OS X", environment, Locale.US))
        assertEquals(',', separator("Mac OS X", emptyMap(), Locale.GERMANY))
    }

    @Test
    fun theVariables_areReadInPosixOrder() {
        val all = mapOf("LANG" to "en_US", "LC_NUMERIC" to "en_GB", "LC_ALL" to "de_DE")

        assertEquals(',', separator("Linux", all, Locale.US))
        assertEquals('.', separator("Linux", all - "LC_ALL", Locale.GERMANY))
        assertEquals(',', separator("Linux", mapOf("LANG" to "de_DE"), Locale.US))
    }

    @Test
    fun anEmptyVariable_isSkipped() {
        val environment = mapOf("LC_ALL" to "", "LC_NUMERIC" to "", "LANG" to "de_DE.UTF-8")

        assertEquals(',', separator("Linux", environment, Locale.US))
    }

    @Test
    fun codesetAndModifier_areNotPartOfTheLocale() {
        listOf("de_DE", "de_DE.UTF-8", "de_DE@euro", "de_DE.ISO-8859-15@euro", "de").forEach {
            assertEquals(Locale.forLanguageTag(it.take(5).replace('_', '-')), posixNumericLocale(mapOf("LANG" to it)::get), it)
        }
    }

    @Test
    fun theCLocale_writesAPoint_evenBeforeALaterVariable() {
        listOf("C", "C.UTF-8", "POSIX").forEach {
            assertEquals('.', separator("Linux", mapOf("LC_NUMERIC" to it, "LANG" to "de_DE"), Locale.GERMANY), it)
        }
    }

    @Test
    fun withoutAUsableVariable_javaDecides() {
        listOf(emptyMap(), mapOf("LANG" to ""), mapOf("LANG" to "german"), mapOf("LC_ALL" to ".UTF-8")).forEach {
            assertEquals(',', separator("Linux", it, Locale.GERMANY), it.toString())
            assertEquals('.', separator("Linux", it, Locale.US), it.toString())
        }
    }

    private fun separator(osName: String, environment: Map<String, String>, javaFormatLocale: Locale): Char =
        decimalSeparatorOf(osName, environment::get, javaFormatLocale)
}
