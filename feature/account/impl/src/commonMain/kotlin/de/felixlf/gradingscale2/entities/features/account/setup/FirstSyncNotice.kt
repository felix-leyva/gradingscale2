package de.felixlf.gradingscale2.entities.features.account.setup

/** The card on the screen of a new device. */
internal sealed interface FirstSyncNotice {
    data object None : FirstSyncNotice

    /** Signed out, and nothing here yet. */
    data object SignInOffer : FirstSyncNotice

    /**
     * The first sync brings data. [done] and [total] are null while nobody knows the total. [isDownload] is false after a
     * restart, when the direction is not known any more.
     */
    data class Getting(val done: Int?, val total: Int?, val isDownload: Boolean) : FirstSyncNotice
}
