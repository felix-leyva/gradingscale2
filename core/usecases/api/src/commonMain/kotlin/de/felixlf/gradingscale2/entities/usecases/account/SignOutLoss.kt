package de.felixlf.gradingscale2.entities.usecases.account

/** What a removal at a sign-out can destroy for good, for the sheet to name, and what the teacher has agreed to. */
data class SignOutLoss(
    /** Changes and grades set aside that exist only here. */
    val unsentChanges: Int = 0,

    /**
     * The server could not be asked (offline, sign-in expired, no answer, first sync not finished). An expired sign-in can
     * mean that the account was deleted, and then this device has the last copy.
     */
    val isServerUnchecked: Boolean = false,

    /** Grade scales and weighted grades of the replaced Android app that could not be taken over yet. Nobody else has them. */
    val hasOldAppData: Boolean = false,
) {
    fun isWithin(accepted: SignOutLoss): Boolean = unsentChanges <= accepted.unsentChanges &&
        (!isServerUnchecked || accepted.isServerUnchecked) &&
        (!hasOldAppData || accepted.hasOldAppData)
}
