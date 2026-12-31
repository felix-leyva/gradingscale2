package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.uicomponents.country.Countries
import de.felixlf.gradingscale2.uicomponents.country.CountryCatalog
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

    private val english = Countries.inLanguage("en")

    private fun names(country: String?, query: String = "", countries: CountryCatalog = english) =
        officialScales(catalogue, country, query, countries).map { it.name }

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
    fun theQueryAlsoLooksAtTheCountryNameOnTheScreen() {
        val german = Countries.inLanguage("de")

        assertEquals(listOf("Grundschule", "Oberstufe"), names("DE", "Deutschland", german))
        assertEquals(listOf("Grundschule", "Oberstufe"), names(null, "germany", german))
        assertEquals(listOf("Letter grades"), names(null, "vereinigte letter", german))
        assertEquals(listOf("Sobresaliente"), names(null, "españa", Countries.inLanguage("es")))
        assertEquals(emptyList(), names(null, "Deutschland"))
    }

    @Test
    fun theCatalogueNameGoesWithTheScale_forTheImport() {
        val german = Countries.inLanguage("de")

        assertEquals(OfficialScale("USA", "Letter grades"), officialScales(catalogue, "US", "vereinigte", german).single())
    }

    /** A repeated name would give two rows the same key, which the list refuses. */
    @Test
    fun aNameTheCatalogueRepeats_isListedOnce() {
        val repeated = listOf(
            CountryGradingScales("Germany", listOf("A", "A")),
            CountryGradingScales("Germany", listOf("B", "A")),
        )

        val scales = officialScales(repeated, "DE", "", english)

        assertEquals(listOf("A", "B"), scales.map { it.name })
        assertEquals(2, scales.map { it.key }.toSet().size)
    }
}
