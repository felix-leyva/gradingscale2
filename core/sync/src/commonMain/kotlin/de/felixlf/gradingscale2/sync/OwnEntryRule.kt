package de.felixlf.gradingscale2.sync

import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** So that "last seen" is not older than this for an app that is open, at the price of one small request. */
private val BETWEEN_ENTRIES = 1.hours

internal object OwnEntryRule {
    /**
     * [lastTry] is that of this process, null for none. It counts tries and not successes, and asks no server what is there: so
     * no answer can make a device write in every round. By the wall clock, because a monotonic one stops while a phone sleeps;
     * one that was set back says nothing about the time since, so an entry is due then.
     */
    fun isDue(lastTry: Instant?, now: Instant): Boolean = lastTry == null || now < lastTry || now - lastTry >= BETWEEN_ENTRIES
}
