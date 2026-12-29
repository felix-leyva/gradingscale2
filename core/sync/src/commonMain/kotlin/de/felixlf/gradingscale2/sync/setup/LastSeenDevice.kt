package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.device.AccountDevice

/** The other device that the account saw last, to say where its data comes from. Null if no device has an entry. */
internal fun lastSeenDevice(devices: List<AccountDevice>, ownDeviceId: String?): AccountDevice? = devices
    .filterNot { it.id == ownDeviceId }
    .maxWithOrNull(compareBy<AccountDevice> { it.lastSeen }.thenBy { it.id })
