package de.felixlf.gradingscale2.sharedprefs

import kotlinx.serialization.Serializable

@Serializable
data class AppPreferences(
    val lastSelectedGradeScaleId: String?,
    /** Defaulted so files written before #22 (no key) decode to true; ignoreUnknownKeys already covers newer files. */
    val gradingAutoAdvance: Boolean = true,
) {
    companion object {
        val default = AppPreferences(
            lastSelectedGradeScaleId = null,
        )
    }
}
