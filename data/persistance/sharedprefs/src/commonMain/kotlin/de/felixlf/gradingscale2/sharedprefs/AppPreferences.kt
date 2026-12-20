package de.felixlf.gradingscale2.sharedprefs

import kotlinx.serialization.Serializable

@Serializable
data class AppPreferences(
    val lastSelectedGradeScaleId: String?,
    /** Defaulted so files written before #22 (no key) decode to true; ignoreUnknownKeys already covers newer files. */
    val gradingAutoAdvance: Boolean = true,
    /** Defaulted so files written before #23 decode to false (criteria in rows, the board's default). */
    val gradingAxesSwapped: Boolean = false,
) {
    companion object {
        val default = AppPreferences(
            lastSelectedGradeScaleId = null,
        )
    }
}
