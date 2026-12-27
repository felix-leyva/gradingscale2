package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import kotlin.test.Test
import kotlin.test.assertEquals

class OfficialScalesTest {
    private val catalogue = listOf(
        CountryGradingScales("Spain", listOf("Sobresaliente")),
        CountryGradingScales("USA", listOf("Letter grades")),
        CountryGradingScales("International", listOf("IB 1–7")),
        CountryGradingScales("Atlantis", listOf("Old scale")),
        CountryGradingScales("Germany", listOf("Grundschule", "Oberstufe")),
    )

    private fun names(country: String?, query: String = "") = officialScales(catalogue, country, query).map { it.name }

    @Test
    fun aCountryHasItsScales_andThoseOfNoRealCountry() {
        assertEquals(listOf("IB 1–7", "Old scale", "Grundschule", "Oberstufe"), names("DE"))
        assertEquals(listOf("Letter grades", "IB 1–7", "Old scale"), names("US"))
        assertEquals(listOf("IB 1–7", "Old scale"), names("FR"))
    }

    @Test
    fun withoutACountry_allAreShown() {
        assertEquals(6, names(null).size)
    }

    @Test
    fun theQueryLooksAtTheScaleAndItsCatalogueCountry() {
        assertEquals(listOf("Oberstufe"), names("DE", "OBER"))
        assertEquals(listOf("Grundschule", "Oberstufe"), names("DE", "germ"))
        assertEquals(listOf("IB 1–7"), names("DE", "ib international"))
        assertEquals(emptyList(), names("DE", "sobresaliente"))
    }

    @Test
    fun theCatalogueNameGoesWithTheScale_forTheImport() {
        assertEquals(OfficialScale("USA", "Letter grades"), officialScales(catalogue, "US", "letter").single())
    }

    /** A repeated name would give two rows the same key, which the list refuses. */
    @Test
    fun aNameTheCatalogueRepeats_isListedOnce() {
        val repeated = listOf(
            CountryGradingScales("Germany", listOf("A", "A")),
            CountryGradingScales("Germany", listOf("B", "A")),
        )

        val scales = officialScales(repeated, "DE", "")

        assertEquals(listOf("A", "B"), scales.map { it.name })
        assertEquals(2, scales.map { it.key }.toSet().size)
    }
}
