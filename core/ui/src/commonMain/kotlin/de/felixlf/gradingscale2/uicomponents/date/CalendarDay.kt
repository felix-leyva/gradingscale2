package de.felixlf.gradingscale2.uicomponents.date

import kotlin.time.Instant

/** A day as the parts which a date pattern of the strings takes; [month] is its name. */
data class CalendarDay(val day: String, val month: String, val year: String) {
    companion object {
        /** In UTC: where these dates are shown, a day more or less does not matter. */
        fun of(millis: Long, months: List<String>): CalendarDay {
            val (year, month, day) = Instant.fromEpochMilliseconds(millis).toString().substringBefore('T').split('-')
            return CalendarDay(day.toInt().toString(), months[month.toInt() - 1], year)
        }
    }
}
