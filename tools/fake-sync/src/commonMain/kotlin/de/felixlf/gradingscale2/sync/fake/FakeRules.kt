package de.felixlf.gradingscale2.sync.fake

/** The `/users/{uid}` part of `firebase/database.rules.json`. A path without a rule is refused, as is the whole batch. */
internal object FakeRules {
    fun allows(batch: FakeBatch): Boolean = isOwnAccount(batch) && batch.paths.all { allows(batch, it) }

    private fun isOwnAccount(batch: FakeBatch): Boolean = batch.identity.uid == batch.uid &&
        batch.identity.maySync &&
        !FakeValues.exists(batch.database("accountState/${batch.uid}"))

    private fun allows(batch: FakeBatch, keys: List<String>): Boolean = when {
        keys == listOf("meta", "epoch") -> isFirstEpoch(batch)
        keys == listOf("meta", "lastWrite") -> FakeValues.long(batch.new("meta/lastWrite")) == batch.now
        keys.size >= 3 && keys[0] == "meta" && keys[1] == "acks" -> FakeAckRule.allows(batch, keys[2])
        keys.size >= 3 && keys[0] == "meta" && keys[1] == "devices" -> FakeDeviceRule.allows(batch, keys[2])
        keys.size >= 2 && keys[0] == "meta" && keys[1] == "terms" -> FakeTermsRule.allows(batch)
        keys.size >= 2 && keys[0] == "rows" -> FakeRowRule.allows(batch, keys[1])
        else -> false
    }

    /** It comes with the first push, so this refuses every upload of an account that has not accepted the terms. */
    private fun isFirstEpoch(batch: FakeBatch): Boolean = !FakeValues.exists(batch.old("meta/epoch")) &&
        FakeValues.long(batch.new("meta/epoch")) == 1L &&
        FakeValues.exists(batch.new("meta/terms"))
}
