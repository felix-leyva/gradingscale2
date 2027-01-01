package de.felixlf.gradingscale2.sync.fake

import kotlinx.serialization.json.JsonObject

/** The rule of `meta/terms`: the accepted version and the time of the write. It cannot be removed, and its version only rises. */
internal object FakeTermsRule {
    private const val TERMS = "meta/terms"
    private val fields = setOf("v", "at")

    fun allows(batch: FakeBatch): Boolean {
        val stored = batch.new(TERMS) as? JsonObject ?: return false
        return fields.containsAll(stored.keys) && isHigher(batch) && FakeValues.long(stored["at"]) == batch.now
    }

    private fun isHigher(batch: FakeBatch): Boolean {
        val version = batch.new("$TERMS/v")
        val number = FakeValues.double(version) ?: return false
        val accepted = FakeValues.double(batch.old("$TERMS/v"))
        return FakeValues.isWhole(version) && number >= 1 &&
            (!FakeValues.exists(batch.old(TERMS)) || (accepted != null && number > accepted))
    }
}
