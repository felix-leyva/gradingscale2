package de.felixlf.gradingscale2.sync.fake

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * The rule of `rows/{key}`: a known key, no delete, `rev` rises by one, no older schema, ack, doorbell and epoch, and
 * content with living parents or a tombstone without them.
 */
internal object FakeRowRule {
    private const val PART = "(!|([A-Za-z0-9_-]|![0-9A-F]{2})+)"
    private val rowKey = Regex(
        "(gradeScales|grades|rubrics|classes|students|evaluations)~$PART|(classMembers|rosterRows)~$PART~$PART|" +
            "criterionGrades~$PART~$PART~$PART",
    )
    private val collectionName = Regex("[A-Za-z]+")
    private val deviceId = Regex("[A-Za-z0-9_-]+")
    private val required = setOf("c", "s", "rev", "updatedAt", "by")
    private val envelope = required + setOf("deletedAt", "p1", "p2", "p3", "v")

    /** An evaluation can need them back (architecture 7.2). */
    private val keptWhenDeleted = setOf("classes", "rubrics")

    fun allows(batch: FakeBatch, key: String): Boolean {
        val row = "rows/$key"
        return isWritable(batch, row) && isOfItsKey(batch, key) && hasEnvelope(batch, row) && isNextVersion(batch, row) &&
            isAccompanied(batch, row) && FakeParentRule.namesKeys(batch, key) && (isTombstone(batch, row) || isLiving(batch, key))
    }

    private fun isWritable(batch: FakeBatch, row: String): Boolean =
        !FakeValues.isFalse(batch.database("config/sync/pushEnabled")) && FakeValues.exists(batch.new(row))

    private fun isOfItsKey(batch: FakeBatch, key: String): Boolean {
        val collection = FakeValues.string(batch.new("rows/$key/c")) ?: return false
        return rowKey.matches(key) && collectionName.matches(collection) && key.startsWith("$collection~")
    }

    private fun hasEnvelope(batch: FakeBatch, row: String): Boolean {
        val fields = (batch.new(row) as? JsonObject)?.keys ?: return false
        return fields.containsAll(required) && envelope.containsAll(fields) &&
            FakeValues.long(batch.new("$row/updatedAt")) == batch.now
    }

    private fun isNextVersion(batch: FakeBatch, row: String): Boolean {
        val schema = FakeValues.double(batch.new("$row/s"))?.takeIf { it >= 1 && it % 1.0 == 0.0 } ?: return false
        val oldSchema = FakeValues.double(batch.old("$row/s"))
        val minimum = FakeValues.double(batch.database("config/sync/minWriteSchema"))
        val oldRev = FakeValues.long(batch.old("$row/rev")) ?: 0L
        return FakeValues.long(batch.new("$row/rev")) == oldRev + 1 &&
            (!FakeValues.exists(batch.old(row)) || (oldSchema != null && schema >= oldSchema)) &&
            (minimum == null || schema >= minimum)
    }

    private fun isAccompanied(batch: FakeBatch, row: String): Boolean {
        val device = FakeValues.string(batch.new("$row/by"))?.takeIf(deviceId::matches) ?: return false
        return FakeValues.exists(batch.new("meta/epoch")) &&
            FakeValues.long(batch.new("meta/lastWrite")) == batch.now &&
            FakeValues.long(batch.new("meta/acks/$device/at")) == batch.now
    }

    private fun isTombstone(batch: FakeBatch, row: String): Boolean {
        val content = batch.new("$row/v")
        return FakeValues.long(batch.new("$row/deletedAt")) == batch.now &&
            (!FakeValues.exists(content) || isKept(FakeValues.string(batch.new("$row/c")), content))
    }

    private fun isKept(collection: String?, content: JsonElement): Boolean =
        collection != null && collection in keptWhenDeleted && FakeContentRule.allows(collection, content)

    private fun isLiving(batch: FakeBatch, key: String): Boolean =
        !FakeValues.exists(batch.new("rows/$key/deletedAt")) &&
            FakeContentRule.allows(key.substringBefore('~'), batch.new("rows/$key/v")) &&
            FakeParentRule.allows(batch, key)
}
