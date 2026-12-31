package de.felixlf.gradingscale2.features.import.shared

import kotlin.time.Instant

/** "Dec 2026" of a server time, in UTC: a day more or less does not matter for a month. */
internal fun monthAndYear(millis: Long, months: List<String>): String {
    val date = Instant.fromEpochMilliseconds(millis).toString()
    val (year, month) = date.split('-')
    return "${months[month.toInt() - 1]} $year"
}
