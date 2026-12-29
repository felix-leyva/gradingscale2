package de.felixlf.gradingscale2.entities.sync

import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * The bodies of the `PATCH` under `/users/{uid}` which replace or delete the entry of one device. They leave
 * `meta/lastWrite` out, which would wake all other devices.
 */
object DeviceEntryEncoder {
    fun body(deviceId: String, device: DeviceDescription): String {
        requireSyncDeviceId(deviceId)
        return buildJsonObject {
            putJsonObject("meta/devices/$deviceId") {
                device.name?.let { put("name", it) }
                put("kind", device.kind.wireName)
                put("lastSeen", SyncBatchEncoder.serverTime)
            }
        }.toString()
    }

    /** The body which deletes that entry. */
    fun removal(deviceId: String): String {
        requireSyncDeviceId(deviceId)
        return buildJsonObject { put("meta/devices/$deviceId", JsonNull) }.toString()
    }
}
