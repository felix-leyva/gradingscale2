package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import kotlin.time.Clock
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

    /** Null if it is not time. Asking counts as the try, whatever comes of it, also if the platform cannot say what it is. */
    internal fun nextFor(account: SyncPermit.Run): DeviceDescription? {
        val now = clock.now()
        if (!OwnEntryRule.isDue(lastTries[account], now)) return null
        lastTries[account] = now
        return device.describe()
    }
}
