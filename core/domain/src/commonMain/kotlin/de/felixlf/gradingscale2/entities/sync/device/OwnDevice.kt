package de.felixlf.gradingscale2.entities.sync.device

/**
 * What this device tells the account about itself. Only the sync engine asks, so a build without sync never reads it. The
 * implementations are in `:composeApp`, with the one rule for what a device may be called.
 */
fun interface OwnDevice {
    fun describe(): DeviceDescription
}
