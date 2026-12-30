package de.felixlf.gradingscale2.features.import.dialogs

import kotlin.time.Instant

/** A day as texts, because each language puts them in its own order. */
internal data class CheckDate(val year: String, val month: String, val day: String) {
    companion object {
        private val isoDay = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

        /** Null for anything but a real day as `yyyy-MM-dd`. */
        fun parseOrNull(text: String?): CheckDate? {
            if (text == null || !isoDay.matches(text) || Instant.parseOrNull("${text}T00:00:00Z") == null) return null
            val (year, month, day) = text.split('-')
            return CheckDate(year, month, day)
        }
    }
}
