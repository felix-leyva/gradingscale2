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

    @Test
    fun theDevice_followsTheFormatLocale_notTheDisplayLanguage() = asMacOs {
        // As macOS, where the variables of the machine which runs this test are not read.
        assertEquals(',', deviceSeparator(display = Locale.US, format = Locale.GERMANY))
        assertEquals('.', deviceSeparator(display = Locale.GERMANY, format = Locale.US))
    }

    private fun deviceSeparator(display: Locale, format: Locale): Char {
        Locale.setDefault(Locale.Category.DISPLAY, display)
        Locale.setDefault(Locale.Category.FORMAT, format)
        return deviceDecimalSeparator()
    }

    /** Puts the system name and both locales back, as they belong to the whole test process. */
    private fun asMacOs(test: () -> Unit) {
        val osName = System.getProperty("os.name")
        val display = Locale.getDefault(Locale.Category.DISPLAY)
        val format = Locale.getDefault(Locale.Category.FORMAT)
        try {
            System.setProperty("os.name", "Mac OS X")
            test()
        } finally {
            System.setProperty("os.name", osName)
            Locale.setDefault(Locale.Category.DISPLAY, display)
            Locale.setDefault(Locale.Category.FORMAT, format)
        }
    }

    private fun separator(osName: String, environment: Map<String, String>, javaFormatLocale: Locale): Char =
        decimalSeparatorOf(osName, environment::get, javaFormatLocale)
}
