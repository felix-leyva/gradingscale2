package de.felixlf.gradingscale2.entities.features.shared

import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedSearchFilterTest {
    private val entries = persistentListOf(
        SharedTestData.entry(1, "Essay"),
        SharedTestData.entry(2, "Speaking test").copy(city = "München", subject = "English"),
        SharedTestData.entry(3, "Oral exam").copy(city = "Berlin", subject = "Español"),
    )

    private fun names(query: String) = entries.matching(query).map { it.name }

    @Test
    fun nameCityAndSubjectAreSearched_withoutCaseAndAccents() {
        assertEquals(listOf("Speaking test"), names("munchen"))
        assertEquals(listOf("Oral exam"), names("espanol"))
        assertEquals(listOf("Essay"), names("ESS"))
    }

    @Test
    fun everyWordHasToBeSomewhere() {
        assertEquals(listOf("Oral exam"), names("oral  berlin"))
        assertEquals(emptyList(), names("oral munchen"))
    }

    @Test
    fun aBlankQueryKeepsEverything() {
        assertEquals(entries, entries.matching("  "))
    }
}
