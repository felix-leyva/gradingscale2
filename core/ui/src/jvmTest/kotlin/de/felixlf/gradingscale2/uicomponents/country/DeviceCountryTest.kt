package de.felixlf.gradingscale2.uicomponents.country

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeviceCountryTest {
    @Test
    fun theRegionOfTheDevice_isItsCountry_andNoneStaysNone() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("es-MX"))
            assertEquals("MX", deviceCountryCode())

            Locale.setDefault(Locale.forLanguageTag("es"))
            assertNull(deviceCountryCode())

            // A region which is no country, as in "English (World)".
            Locale.setDefault(Locale.forLanguageTag("en-001"))
            assertNull(deviceCountryCode())
        } finally {
            Locale.setDefault(before)
        }
    }
}
