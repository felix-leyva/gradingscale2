package de.felixlf.gradingscale2.utils

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class DeviceDecimalSeparatorTest {
    @Test
    fun theNumberFormatOfTheDevice_decides_notItsLanguage() {
        val language = Locale.getDefault(Locale.Category.DISPLAY)
        val format = Locale.getDefault(Locale.Category.FORMAT)
        try {
            Locale.setDefault(Locale.Category.DISPLAY, Locale.US)
            Locale.setDefault(Locale.Category.FORMAT, Locale.GERMANY)
            assertEquals(',', deviceDecimalSeparator())

            Locale.setDefault(Locale.Category.DISPLAY, Locale.GERMANY)
            Locale.setDefault(Locale.Category.FORMAT, Locale.US)
            assertEquals('.', deviceDecimalSeparator())
        } finally {
            Locale.setDefault(Locale.Category.DISPLAY, language)
            Locale.setDefault(Locale.Category.FORMAT, format)
        }
    }
}
