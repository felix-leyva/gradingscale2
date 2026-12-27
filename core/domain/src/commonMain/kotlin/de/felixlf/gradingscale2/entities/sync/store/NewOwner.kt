package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.requireSyncDeviceId

/**
 * The account that the data of this device belongs to from now on. [deviceId] is new for every take-over, never one used
 * before: the sequence starts at 1 again, and the server refuses a number it has seen from this device.
 */
data class NewOwner(val uid: String, val email: String?, val deviceId: String) {
    init {
        requireSyncDeviceId(deviceId)
    }

    /** Without the address, which must not get into a log. */
    override fun toString(): String = "NewOwner(uid=$uid, deviceId=$deviceId)"
}
