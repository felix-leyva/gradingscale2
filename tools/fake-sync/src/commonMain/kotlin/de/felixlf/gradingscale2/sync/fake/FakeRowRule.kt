package de.felixlf.gradingscale2.sync.fake

/** The rule of `rows/{key}`: no delete, `rev` rises by one, no older schema, living parents, ack and doorbell. */
internal object FakeRowRule {
    private val parentFields = listOf("p1", "p2", "p3")
    private val required = listOf("c", "s", "rev", "updatedAt", "by")

    fun allows(batch: FakeBatch, key: String): Boolean {
        val row = "rows/$key"
        return isWritable(batch, row) && hasEnvelope(batch, row) && isNextVersion(batch, row) &&
            isAccompanied(batch, row) && (isTombstone(batch, row) || hasLivingParents(batch, row))
    }

    private fun isWritable(batch: FakeBatch, row: String): Boolean =
        !FakeValues.isFalse(batch.database("config/sync/pushEnabled")) && FakeValues.exists(batch.new(row))

    private fun hasEnvelope(batch: FakeBatch, row: String): Boolean =
        required.all { FakeValues.exists(batch.new("$row/$it")) } && FakeValues.long(batch.new("$row/updatedAt")) == batch.now

    private fun isNextVersion(batch: FakeBatch, row: String): Boolean {
        val schema = FakeValues.double(batch.new("$row/s")) ?: return false
        val oldSchema = FakeValues.double(batch.old("$row/s"))
        val minimum = FakeValues.double(batch.database("config/sync/minWriteSchema"))
        val oldRev = FakeValues.long(batch.old("$row/rev")) ?: 0L
        return FakeValues.long(batch.new("$row/rev")) == oldRev + 1 &&
            (!FakeValues.exists(batch.old(row)) || (oldSchema != null && schema >= oldSchema)) &&
            (minimum == null || schema >= minimum)
    }

    private fun isAccompanied(batch: FakeBatch, row: String): Boolean {
        val device = FakeValues.string(batch.new("$row/by")) ?: return false
        return FakeValues.long(batch.new("meta/lastWrite")) == batch.now &&
            FakeValues.long(batch.new("meta/acks/$device/at")) == batch.now
    }

    private fun isTombstone(batch: FakeBatch, row: String): Boolean = FakeValues.long(batch.new("$row/deletedAt")) == batch.now

    private fun hasLivingParents(batch: FakeBatch, row: String): Boolean =
        !FakeValues.exists(batch.new("$row/deletedAt")) &&
            parentFields.mapNotNull { FakeValues.string(batch.new("$row/$it")) }.all { parent ->
                FakeValues.exists(batch.new("rows/$parent")) && !FakeValues.exists(batch.new("rows/$parent/deletedAt"))
            }
}
