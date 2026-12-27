package de.felixlf.gradingscale2.uicomponents.country

import de.felixlf.gradingscale2.entities.sharing.SharedRequests
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CountriesTest {
    @Test
    fun everyCountry_hasADistinctCodeAShareAccepts_andADistinctName() {
        val all = Countries.all

        assertEquals(249, all.size)
        assertTrue(all.all { SharedRequests.isCountry(it.code) && it.name.isNotBlank() })
        assertEquals(all.size, all.map { it.code }.toSet().size)
        assertEquals(all.size, all.map { it.name }.toSet().size)
    }

    @Test
    fun all_isSortedByName_withAccentsAsTheirBaseLetters() {
        val names = Countries.all.map { it.name }

        assertEquals("Afghanistan", names.first())
        assertEquals("Albania", names[names.indexOf("Åland Islands") + 1])
    }

    @Test
    fun byCode_knowsTheCodeOnly() {
        assertEquals("Germany", Countries.byCode("DE")?.name)
        assertNull(Countries.byCode("ZZ"))
        assertNull(Countries.byCode("de"))
    }

    @Test
    fun matching_ignoresCaseAndAccents() {
        assertEquals(listOf("TR"), Countries.matching("TURKIYE").map { it.code })
        assertEquals(listOf("AT"), Countries.matching("  austri ").map { it.code })
    }

    @Test
    fun matching_putsNamesStartingWithTheQueryFirst() {
        val names = Countries.matching("guin").map { it.name }

        assertEquals(listOf("Guinea", "Guinea-Bissau", "Equatorial Guinea", "Papua New Guinea"), names)
    }

    @Test
    fun matching_findsCountriesByTheirOtherNames() {
        assertEquals("US", Countries.matching("usa").first().code)
        assertEquals(listOf("GB", "UA"), Countries.matching("uk").take(2).map { it.code })
        assertEquals(listOf("GB"), Countries.matching("Engl").map { it.code })
        assertEquals(listOf("TR"), Countries.matching("turkey").map { it.code })
    }

    @Test
    fun matching_acceptsTheOtherSpellings() {
        assertEquals("LC", Countries.matching("saint lucia").single().code)
        assertEquals("BA", Countries.matching("bosnia and").single().code)
        assertEquals("CI", Countries.matching("Côte d’Ivoire").single().code)
        assertEquals("TL", Countries.matching("timor leste").single().code)
        assertEquals("EE", Countries.matching("eston").single().code)
    }

    @Test
    fun matching_ignoresDotsAndDoubleSpaces() {
        assertEquals("PS", Countries.matching("palestine").first().code)
        assertEquals("CD", Countries.matching("congo kinshasa").first().code)
        assertEquals("VI", Countries.matching("us virgin").first().code)
        assertEquals("VN", Countries.matching("viet nam").first().code)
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
        assertEquals(Countries.all, Countries.matching("  "))
        assertTrue(Countries.matching("xyzzy").isEmpty())
    }
}
