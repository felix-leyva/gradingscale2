package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * What this device writes about itself into its account, and when. One for the whole process: a worker that starts again, or
 * the same account after another sign-in, must not write once more. Asked by one round at a time.
 */
class OwnDeviceEntry(
    private val device: OwnDevice,
    private val clock: Clock,
) {
    private val lastTries = mutableMapOf<SyncPermit.Run, Instant>()

    /** Held by the write that is on its way, or by a sign-out. */
    private val gate = Mutex()

    /** [write] if the entry of [account] is due. Nothing while it is held, which does not count as a try. */
    internal suspend fun writeIfDue(account: SyncPermit.Run, write: suspend (DeviceDescription) -> Unit) {
        if (!gate.tryLock()) return
        try {
            nextFor(account)?.let { write(it) }
        } finally {
            gate.unlock()
        }
    }

    /**
     * Waits for the write on its way, at most [longestWait]. True: no other begins before [release], so an entry that is
     * removed meanwhile cannot come back. False: a write is still on its way.
     */
    internal suspend fun hold(longestWait: Duration): Boolean {
        // The wait can end right after the lock was taken; its result alone would leave the gate locked for good then
        var isHeld = false
        try {
            withTimeoutOrNull(longestWait) {
                gate.lock()
                isHeld = true
            }
        } catch (cancellation: CancellationException) {
            if (isHeld) gate.unlock()
            throw cancellation
        }
        return isHeld
    }

    /** Only after [hold] was true. */
    internal fun release() = gate.unlock()

    /** The entry of [account] is being removed, so the next one is due at once. Only while held. */
    internal fun forget(account: SyncPermit.Run) {
        lastTries.remove(account)
    }

    /** Null if it is not time. Asking counts as the try, whatever comes of it, also if the platform cannot say what it is. */
    internal fun nextFor(account: SyncPermit.Run): DeviceDescription? {
        val now = clock.now()
        if (!OwnEntryRule.isDue(lastTries[account], now)) return null
        lastTries[account] = now
        return device.describe()
    }
}
