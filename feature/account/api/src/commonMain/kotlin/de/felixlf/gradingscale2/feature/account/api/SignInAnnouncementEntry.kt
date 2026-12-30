package de.felixlf.gradingscale2.feature.account.api

/**
 * Says once per sign-in made in this run that this device is in sync, with a snackbar. The host runs it for as long as the
 * app is on screen; it returns never.
 */
fun interface SignInAnnouncementEntry {
    suspend operator fun invoke()
}
