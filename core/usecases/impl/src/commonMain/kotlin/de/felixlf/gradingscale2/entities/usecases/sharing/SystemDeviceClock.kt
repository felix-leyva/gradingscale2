package de.felixlf.gradingscale2.entities.usecases.sharing

import kotlin.time.Clock

internal class SystemDeviceClock : DeviceClock {
    override fun invoke(): Long = Clock.System.now().toEpochMilliseconds()
}
