package de.felixlf.gradingscale2.entities.sync.transport

import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Reads the devices out of `meta`. It never fails: an entry it cannot read is left out, because one written by a newer
 * app must not stop the sync of all others.
 */
internal object AccountDeviceAnswers {
    /** Only what has an entry is a device: the ack stays on the server after the entry was deleted. */
    fun of(meta: JsonObject?): ImmutableList<AccountDevice> {
        val acks = meta?.get("acks") as? JsonObject
        val entries = meta?.get("devices") as? JsonObject
        return entries.orEmpty().mapNotNull { (id, entry) -> device(id, entry, ack = acks?.get(id)) }.toImmutableList()
    }

    private fun device(id: String, entry: JsonElement, ack: JsonElement?): AccountDevice? {
        if (entry !is JsonObject) return null
        val lastSeen = listOfNotNull(time(entry["lastSeen"]), time((ack as? JsonObject)?.get("at"))).maxOrNull() ?: return null
        return AccountDevice(id, text(entry["name"])?.ifBlank { null }, DeviceKind.of(text(entry["kind"])), lastSeen)
    }

    private fun time(value: JsonElement?): Long? = (value as? JsonPrimitive)?.longOrNull

    private fun text(value: JsonElement?): String? = (value as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
}
