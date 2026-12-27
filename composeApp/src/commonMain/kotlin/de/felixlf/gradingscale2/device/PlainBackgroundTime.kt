package de.felixlf.gradingscale2.device

import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime

/** Where there is nothing to ask the system for: Android, desktop and web leave a hidden app some time or all of it. */
internal class PlainBackgroundTime : BackgroundTime {
    override suspend fun during(block: suspend () -> Unit) = block()
}
