package de.felixlf.gradingscale2.account.browser

/** Tells the desktop that a program is about to be opened, so that it may come to the front (#248). */
internal fun interface LaunchAnnouncer {
    /** The id to hand to the opened program, or null when nothing was announced. */
    fun announce(): String?
}
