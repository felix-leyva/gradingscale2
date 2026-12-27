package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import de.felixlf.gradingscale2.sync.OwnDeviceEntry
import kotlin.time.Clock
import kotlin.time.Instant

/** What a process says about its device. Without a [clock] of the test no time passes, so it says it once. */
internal fun ownDeviceEntry(
    clock: Clock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(0)
    },
    device: OwnDevice = OwnDevice { DeviceDescription("Pixel 8", DeviceKind.Phone) },
) = OwnDeviceEntry(device, clock)
