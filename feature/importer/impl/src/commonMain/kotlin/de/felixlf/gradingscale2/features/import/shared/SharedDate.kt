package de.felixlf.gradingscale2.features.import.shared

import kotlin.time.Instant

/** "Dec 2026" of a server time, in UTC: a day more or less does not matter for a month. */
internal fun monthAndYear(millis: Long, months: List<String>): String {
    val date = Instant.fromEpochMilliseconds(millis).toString()
    val (year, month) = date.split('-')
    return "${months[month.toInt() - 1]} $year"
}

/** "12 Dec" of a device time, in UTC like [monthAndYear]. */
internal fun dayAndMonth(millis: Long, months: List<String>): String {
    val date = Instant.fromEpochMilliseconds(millis).toString()
    val (_, month, day) = date.substringBefore('T').split('-')
    return "${day.toInt()} ${months[month.toInt() - 1]}"
}

/** "12 December 2026" of a device time, in UTC like [monthAndYear]. */
internal fun dayMonthAndYear(millis: Long, months: List<String>): String {
    val date = Instant.fromEpochMilliseconds(millis).toString()
    val (year, month, day) = date.substringBefore('T').split('-')
    return "${day.toInt()} ${months[month.toInt() - 1]} $year"
}
