package de.felixlf.gradingscale2.features.sharing

import kotlin.time.Instant

/** "26 Dec 2026" of a server time, in UTC: a day more or less does not matter in this list. */
internal fun dayMonthAndYear(millis: Long, months: List<String>): String {
    val (year, month, day) = Instant.fromEpochMilliseconds(millis).toString().substringBefore('T').split('-')
    return "${day.toInt()} ${months[month.toInt() - 1]} $year"
}
