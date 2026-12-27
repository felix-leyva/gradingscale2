package de.felixlf.gradingscale2.sync.fake

import kotlinx.serialization.json.JsonObject

/** The rule of `meta/acks/{device}`: it cannot be removed, its number only rises and it names the account's epoch. */
internal object FakeAckRule {
    private const val TEXT_LIMIT = 128
    private val fields = setOf("seq", "batch", "at", "epoch")
    private val deviceId = Regex("[A-Za-z0-9_-]*[A-Za-z_-][A-Za-z0-9_-]*")

    fun allows(batch: FakeBatch, device: String): Boolean {
        val ack = "meta/acks/$device"
        return isDeviceId(device) && isBounded(batch, ack) && isNext(batch, ack) &&
            FakeValues.long(batch.new("$ack/at")) == batch.now &&
            batch.new("$ack/epoch") == batch.new("meta/epoch")
    }

    private fun isDeviceId(device: String): Boolean = device.length <= TEXT_LIMIT && deviceId.matches(device)

    private fun isBounded(batch: FakeBatch, ack: String): Boolean {
        val stored = batch.new(ack) as? JsonObject ?: return false
        return fields.containsAll(stored.keys) &&
            (!FakeValues.exists(stored["batch"]) || FakeValues.isText(stored["batch"], TEXT_LIMIT))
    }

    private fun isNext(batch: FakeBatch, ack: String): Boolean {
        val seq = batch.new("$ack/seq")
        val number = FakeValues.double(seq) ?: return false
        val oldSeq = FakeValues.double(batch.old("$ack/seq"))
        return FakeValues.isWhole(seq) && number >= 1 &&
            (!FakeValues.exists(batch.old(ack)) || (oldSeq != null && number > oldSeq))
    }
}
