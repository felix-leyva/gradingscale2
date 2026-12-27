package de.felixlf.gradingscale2.sync.fake

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** The rule of `meta/devices/{device}`: short texts and the time of the write. Unlike an ack it can be removed. */
internal object FakeDeviceRule {
    private const val NAME_LIMIT = 100
    private const val KIND_LIMIT = 40
    private const val TEXT_LIMIT = 1_000

    fun allows(batch: FakeBatch, device: String): Boolean {
        val entry = batch.new("meta/devices/$device")
        return !FakeValues.exists(entry) || (FakeDeviceId.isValid(device) && isEntry(entry, batch.now))
    }

    private fun isEntry(entry: JsonElement, now: Long): Boolean = entry is JsonObject &&
        FakeValues.long(entry["lastSeen"]) == now &&
        entry.all { (field, value) -> isValid(field, value) }

    private fun isValid(field: String, value: JsonElement): Boolean = when (field) {
        "name" -> FakeValues.isText(value, NAME_LIMIT)
        "kind" -> FakeValues.isText(value, KIND_LIMIT)
        else -> FakeValues.isNumber(value) || FakeValues.isBoolean(value) || FakeValues.isText(value, TEXT_LIMIT)
    }
}
