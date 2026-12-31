package de.felixlf.gradingscale2.sharedprefs

import kotlinx.serialization.Serializable

@Serializable
data class AppPreferences(
    val lastSelectedGradeScaleId: String?,
    /** Defaulted so files written before #22 (no key) decode to true; ignoreUnknownKeys already covers newer files. */
    val gradingAutoAdvance: Boolean = true,
    /** Defaulted so files written before #23 decode to false (criteria in rows, the board's default). */
    val gradingAxesSwapped: Boolean = false,
    /** null = nobody is signed in, also in files written before #101. */
    val signedInAccount: StoredSignedInAccount? = null,
    /** null = no account is being deleted, also in files written before #123. */
    val pendingAccountDeletion: StoredAccountDeletion? = null,
    /** null = the sharing rules were never accepted here, also in files written before #298. */
    val acceptedSharingRules: Int? = null,
    /** `CoachMarkScreen` names, as text so that a name from a newer version survives; empty in files written before #351. */
    val seenCoachMarks: Set<String> = emptySet(),
    /**
     * A `ChosenGradePercentage` name; null = never chosen, also in files written before #397. As text, because a name that
     * this version does not know would make the whole file undecodable, and such a file is erased.
     */
    val chosenGradePercentage: String? = null,
    /** A `ShownDecimals` name; null = never chosen, also in files written before #398. As text for the same reason. */
    val shownDecimals: String? = null,
) {
    companion object {
        val default = AppPreferences(
            lastSelectedGradeScaleId = null,
        )
    }
}
