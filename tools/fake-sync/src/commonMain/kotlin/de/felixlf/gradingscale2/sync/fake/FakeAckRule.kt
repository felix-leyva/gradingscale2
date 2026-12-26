package de.felixlf.gradingscale2.sync.fake

/** The rule of `meta/acks/{device}`: it cannot be removed, its number only rises and it names the account's epoch. */
internal object FakeAckRule {
    fun allows(batch: FakeBatch, ack: String): Boolean {
        if (!FakeValues.exists(batch.new(ack))) return false
        val seq = FakeValues.double(batch.new("$ack/seq")) ?: return false
        val oldSeq = FakeValues.double(batch.old("$ack/seq"))
        return FakeValues.long(batch.new("$ack/at")) == batch.now &&
            (!FakeValues.exists(batch.old(ack)) || (oldSeq != null && seq > oldSeq)) &&
            batch.new("$ack/epoch") == batch.new("meta/epoch")
    }
}
