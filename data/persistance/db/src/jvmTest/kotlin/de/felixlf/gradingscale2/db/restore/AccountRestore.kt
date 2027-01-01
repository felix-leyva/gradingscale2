package de.felixlf.gradingscale2.db.restore

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Restores the account [uid] in the steps of `firebase/review/restore.mjs`, without its record. */
internal class AccountRestore(private val admin: AccountAdmin, private val uid: String) {
    /** The account as it is now, without anything if it was emptied. */
    fun backup(): JsonObject = admin.read("users/$uid") as? JsonObject ?: JsonObject(emptyMap())

    /** [orderOf]: another order than that of the script, to show what the order is for. [afterPart] gets the number of parts so far. */
    suspend fun run(
        backup: JsonObject,
        minEpoch: Long = 1,
        rowsPerPart: Int = ROWS_PER_PART,
        orderOf: (List<Pair<String, JsonObject>>) -> List<Pair<String, JsonObject>> = { it },
        afterPart: suspend (count: Int) -> Unit = {},
    ) {
        val plan = RestorePlan.of(backup, backup(), minEpoch)
        admin.update(mapOf(SWITCH to JsonPrimitive(false)))
        val parts = orderOf(plan.rows).chunked(rowsPerPart)
        parts.forEachIndexed { index, part ->
            val meta = if (index == parts.lastIndex) metaOf(plan) else emptyMap()
            val rows = part.associate { (key, row) -> "users/$uid/rows/$key" to row }
            admin.update(rows + meta)
            afterPart(index + 1)
        }
        admin.update(mapOf(SWITCH to JsonNull, "users/$uid/meta/lastWrite" to RestorePlan.SERVER_TIME))
    }

    /** An acceptance that is on the server is never replaced. */
    private fun metaOf(plan: RestorePlan): Map<String, JsonElement> = listOfNotNull(
        "users/$uid/meta/epoch" to JsonPrimitive(plan.epoch),
        plan.terms?.let { "users/$uid/meta/terms" to it },
    ).toMap()

    private companion object {
        const val SWITCH = "config/sync/pushEnabled"
        const val ROWS_PER_PART = 500
    }
}
