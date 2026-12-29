package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import de.felixlf.gradingscale2.entities.sync.requireSyncDeviceId

/**
 * The account that the data of this device belongs to from now on. [deviceId] is new for every take-over, never one used
 * before: the sequence starts at 1 again, and the server refuses a number it has seen from this device. [installationId]: see
 * [InstallationId]. Null until the app has one: a made-up id would later say that this data is an old copy.
 */
data class NewOwner(val uid: String, val email: String?, val deviceId: String, val installationId: String?) {
    init {
        requireSyncDeviceId(deviceId)
    }

    /** Without the address, which must not get into a log. */
    override fun toString(): String = "NewOwner(uid=$uid, deviceId=$deviceId, installationId=$installationId)"
}
