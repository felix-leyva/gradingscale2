package de.felixlf.gradingscale2.uicomponents.date

import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarDayTest {
    private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    @Test
    fun theDayIsTheOneOfUtc() {
        assertEquals(CalendarDay("30", "Nov", "2026"), CalendarDay.of(1_796_083_199_999, months))
        assertEquals(CalendarDay("1", "Dec", "2026"), CalendarDay.of(1_796_083_200_000, months))
    }

    @Test
    fun theFirstMonthAndYearAreThoseOfTheEpoch() {
        assertEquals(CalendarDay("1", "Jan", "1970"), CalendarDay.of(0, months))
    }
}
