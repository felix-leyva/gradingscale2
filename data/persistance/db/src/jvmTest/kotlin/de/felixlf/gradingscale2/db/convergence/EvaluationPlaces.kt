package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Everywhere an evaluation can be: only from there can one still arrive and bring a deleted rubric back. */
internal class EvaluationPlaces(private val worlds: List<SyncWorld>, private val server: ConvergenceServer) {
    /** The evaluations with this rubric that another device has in any form, or that live on the server. */
    suspend fun outside(device: String, rubricId: String): Set<String> =
        worlds.filter { it.deviceId != device }.flatMap { it.evaluationsWith(rubricId) }.toSet() + onServer(rubricId)

    private suspend fun SyncWorld.evaluationsWith(rubricId: String): List<String> {
        val stored = driver.rows("SELECT id FROM evaluation WHERE rubric_id = '$rubricId'").map { it["id"]!! }
        val parked = driver.rows("SELECT row_key, body FROM sync_parked WHERE row_key LIKE '$KEY_START%'")
            .filter { hasRubric(Json.parseToJsonElement(it["body"]!!), rubricId) }.map { idOf(it["row_key"]!!) }
        val onTheWay = driver.rows("SELECT body FROM sync_batch").flatMap { batch ->
            (Json.parseToJsonElement(batch["body"]!!) as JsonObject)
                .filterKeys { it.startsWith("$ROWS/$KEY_START") && it.endsWith(RUBRIC) }
                .filterValues { it == JsonPrimitive(rubricId) }
                .keys.map { idOf(it.removePrefix("$ROWS/").removeSuffix(RUBRIC)) }
        }
        return stored + parked + onTheWay
    }

    private fun onServer(rubricId: String): Set<String> =
        (server.admin.read("users/${worlds.first().uid}/$ROWS") as? JsonObject).orEmpty()
            .filter { (rowKey, row) -> rowKey.startsWith(KEY_START) && hasRubric(row, rubricId) }
            .keys.map(::idOf).toSet()

    /** False for a tombstone, which has no content. */
    private fun hasRubric(row: JsonElement, rubricId: String): Boolean =
        ((row as? JsonObject)?.get("v") as? JsonObject)?.get("rubricId") == JsonPrimitive(rubricId)

    private fun idOf(rowKey: String): String = checkNotNull(RowKeyCodec.decode(rowKey).getOrNull()).components.single()

    private companion object {
        const val ROWS = "rows"
        const val RUBRIC = "/v/rubricId"
        val KEY_START = SyncCollectionType.Evaluations.wireName + "~"
    }
}
