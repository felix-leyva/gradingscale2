package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.features.import.shared.dayAndMonth
import de.felixlf.gradingscale2.features.import.shared.monthAndYear
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedDateTest {
    private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    @Test
    fun theMonthIsTheOneOfUtc() {
        assertEquals("Jan 1970", monthAndYear(0, months))
        assertEquals("Nov 2026", monthAndYear(1_796_083_199_999, months))
        assertEquals("Dec 2026", monthAndYear(1_796_083_200_000, months))
    }

    @Test
    fun theDayIsTheOneOfUtc() {
        assertEquals("30 Nov", dayAndMonth(1_796_083_199_999, months))
        assertEquals("1 Dec", dayAndMonth(1_796_083_200_000, months))
    }
}
