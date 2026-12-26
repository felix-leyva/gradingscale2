package de.felixlf.gradingscale2.entities.models.account

sealed interface AccountSession {
    /** Mobile and web SDKs restore asynchronously; showing SignedOut meanwhile would be wrong. */
    data object Restoring : AccountSession

    data object SignedOut : AccountSession

    /** [survivesRestart] is false when the token could not be stored safely, so the UI can say so. */
    data class SignedIn(val account: Account, val survivesRestart: Boolean) : AccountSession

    /**
     * Stays until sign-in or sign-out, also across restarts. [account] is null if the stored one cannot be opened; a
     * locked keychain causes that too, so a later start with it unlocked may be [SignedIn] again.
     */
    data class SignInExpired(val account: Account?) : AccountSession
}
