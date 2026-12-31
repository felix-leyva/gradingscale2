package de.felixlf.gradingscale2.uicomponents.country

import de.felixlf.gradingscale2.entities.sharing.SharedRequests
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CountriesTest {
    private val english = Countries.inLanguage("en")

    @Test
    fun everyCountry_hasADistinctCodeAShareAccepts_andADistinctName() {
        val all = english.all

        assertEquals(249, all.size)
        assertTrue(all.all { SharedRequests.isCountry(it.code) && it.name.isNotBlank() })
        assertEquals(all.size, all.map { it.code }.toSet().size)
        assertEquals(all.size, all.map { it.name }.toSet().size)
    }

    @Test
    fun all_isSortedByName_withAccentsAsTheirBaseLetters() {
        val names = english.all.map { it.name }

        assertEquals("Afghanistan", names.first())
        assertEquals("Albania", names[names.indexOf("Åland Islands") + 1])
    }

    @Test
    fun byCode_knowsTheCodeOnly() {
        assertEquals("Germany", english.byCode("DE")?.name)
        assertNull(english.byCode("ZZ"))
        assertNull(english.byCode("de"))
    }

    @Test
    fun matching_ignoresCaseAndAccents() {
        assertEquals(listOf("TR"), english.matching("TURKIYE").map { it.code })
        assertEquals(listOf("AT"), english.matching("  austri ").map { it.code })
    }

    @Test
    fun matching_putsNamesStartingWithTheQueryFirst() {
        val names = english.matching("guin").map { it.name }

        assertEquals(listOf("Guinea", "Guinea-Bissau", "Equatorial Guinea", "Papua New Guinea"), names)
    }

    @Test
    fun matching_findsCountriesByTheirOtherNames() {
        assertEquals("US", english.matching("usa").first().code)
        assertEquals(listOf("GB", "UA"), english.matching("uk").take(2).map { it.code })
        assertEquals(listOf("GB"), english.matching("Engl").map { it.code })
        assertEquals(listOf("TR"), english.matching("turkey").map { it.code })
    }

    @Test
    fun matching_acceptsTheOtherSpellings() {
        assertEquals("LC", english.matching("saint lucia").single().code)
        assertEquals("BA", english.matching("bosnia and").single().code)
        assertEquals("CI", english.matching("Côte d’Ivoire").single().code)
        assertEquals("TL", english.matching("timor leste").single().code)
        assertEquals("EE", english.matching("eston").single().code)
    }

    @Test
    fun matching_ignoresDotsAndDoubleSpaces() {
        assertEquals("PS", english.matching("palestine").first().code)
        assertEquals("CD", english.matching("congo kinshasa").first().code)
        assertEquals("VI", english.matching("us virgin").first().code)
        assertEquals("VN", english.matching("viet nam").first().code)
    }

    @Test
    fun named_takesTheWholeNameOrAnotherName() {
        assertEquals("US", Countries.named("USA")?.code)
        assertEquals("DE", Countries.named(" germany ")?.code)
        assertNull(Countries.named("International"))
        assertNull(Countries.named("Germ"))
        assertNull(Countries.named(""))
    }

    @Test
    fun matching_blankIsEverything_andNonsenseIsNothing() {
        assertEquals(english.all, english.matching("  "))
        assertTrue(english.matching("xyzzy").isEmpty())
    }
}
