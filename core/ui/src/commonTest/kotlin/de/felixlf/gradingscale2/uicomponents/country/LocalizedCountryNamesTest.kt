package de.felixlf.gradingscale2.uicomponents.country

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocalizedCountryNamesTest {
    private val codes = countryTable.map { it.code }.toSet()
    private val german = Countries.inLanguage("de")
    private val spanish = Countries.inLanguage("es")

    @Test
    fun everyCodeHasADistinctNameInEachLanguage() {
        listOf(germanCountryNames, spanishCountryNames).forEach { names ->
            assertEquals(codes, names.keys)
            assertTrue(names.values.none(String::isBlank))
            assertEquals(names.size, names.values.toSet().size)
        }
    }

    @Test
    fun theLanguageOfTheTextsChoosesTheName() {
        val names = listOf("en", "de", "es", "fr", "").map { Countries.inLanguage(it).byCode("DE")?.name }

        assertEquals(listOf("Germany", "Deutschland", "Alemania", "Germany", "Germany"), names)
    }

    @Test
    fun aCountryIsFoundByItsNameAndByTheEnglishOne() {
        assertEquals("DE", german.matching("Deutschland").single().code)
        assertEquals("DE", german.matching("germany").single().code)
        assertEquals("DE", spanish.matching("alemania").single().code)
        assertEquals("DE", spanish.matching("Germany").single().code)
        assertEquals("AT", german.matching("osterreich").single().code)
        assertEquals("US", german.matching("usa").first().code)
        assertEquals("GB", spanish.matching("uk").first().code)
    }

    @Test
    fun commonGermanAndSpanishNamesFindTheCountry() {
        val germanNames = listOf("Großbritannien", "Grossbritannien", "England", "Elfenbeinküste", "Weißrussland", "Holland")
        val spanishNames = listOf("Gran Bretaña", "Inglaterra", "Holanda", "Costa de Marfil", "EE. UU.", "República Checa")

        assertEquals(listOf("GB", "GB", "GB", "CI", "BY", "NL"), germanNames.map { german.matching(it).firstOrNull()?.code })
        assertEquals(listOf("GB", "GB", "NL", "CI", "US", "CZ"), spanishNames.map { spanish.matching(it).firstOrNull()?.code })
    }

    /** `named` takes the first country which fits, so a name of two countries would pick by chance. */
    @Test
    fun noOtherNameBelongsToTwoCountries() {
        val names = listOf(countryTable.associate { it.code to it.name }, germanCountryNames, spanishCountryNames)
            .flatMap { table -> table.map { (code, name) -> countrySearchKey(name) to code } }
        val aliases = countryAliases.flatMap { (code, others) -> others.map { countrySearchKey(it) to code } }
        val shared = (names + aliases).groupBy({ it.first }, { it.second }).filterValues { it.toSet().size > 1 }

        assertEquals(emptySet(), shared.keys.intersect(aliases.map { it.first }.toSet()))
    }

    @Test
    fun aFiledNameIsShownInTheLanguage_andKeptWhenItIsNoCountry() {
        val filed = listOf("Germany", "USA", "International")

        assertEquals(listOf("Deutschland", "Vereinigte Staaten", "International"), filed.map(german::shownName))
        assertEquals(listOf("Alemania", "Estados Unidos", "International"), filed.map(spanish::shownName))
        assertEquals(listOf("Germany", "United States", "International"), filed.map(Countries.inLanguage("en")::shownName))
    }

    @Test
    fun namesOnTheScreenComeBeforeEnglishOnes() {
        val codes = german.matching("island").map { it.code }

        assertEquals("IS", codes.first())
        assertTrue("MH" in codes, "Marshall Islands by its English name")
    }

    /** "Österreich" stands with O, "Ägypten" with A: not after Z, where their code points are. */
    @Test
    fun theCountriesAreSortedByTheNameOnTheScreen() {
        val germanNames = german.all.map { it.name }
        val spanishCodes = spanish.all.map { it.code }

        assertEquals(listOf("Afghanistan", "Ägypten", "Ålandinseln", "Albanien"), germanNames.take(4))
        assertTrue(germanNames.indexOf("Österreich") in germanNames.indexOf("Oman")..germanNames.indexOf("Pakistan"))
        assertTrue(spanishCodes.indexOf("DE") < spanishCodes.indexOf("AR"), "Alemania before Argentina")
    }

    @Test
    fun theOlderScalesAreMatchedByEnglishNamesOnly() {
        assertEquals("DE", Countries.named("Germany")?.code)
        assertNull(Countries.named("Deutschland"))
    }
}
