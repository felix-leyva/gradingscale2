package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * What `firebase/review/restorePlan.mjs` writes, a second time in Kotlin, so that the engine is tested against it.
 * [RestorePlanTest] holds both to the same files. [rows] are in the order of writing.
 * [terms] is what the script writes at `meta/terms`, if anything.
 */
internal class RestorePlan(val rows: List<Pair<String, JsonObject>>, val epoch: Long, val terms: JsonElement?) {
    companion object {
        val SERVER_TIME = JsonObject(mapOf(".sv" to JsonPrimitive("timestamp")))
        private val collections = SyncCollectionType.entries.map { it.wireName }
        private val parentFields = listOf("p1", "p2", "p3")

        /** [backup] and [current] are the whole tree of one account. */
        fun of(backup: JsonObject, current: JsonObject, minEpoch: Long = 1): RestorePlan {
            val (old, now) = listOf(backup, current).map(::rowsOf)
            val alive = survivors(old)
            val rows = (old.keys + now.keys).map { key ->
                val rev = maxOf(old[key]?.revision ?: 0, now[key]?.revision ?: 0) + 1
                key to if (key in alive) living(old.getValue(key), rev) else tombstone(old[key] ?: now.getValue(key), rev)
            }
            val (living, deleted) = rows.partition { (_, row) -> row.isAlive }
            val childrenFirst = deleted.sortedWith(compareByDescending<Pair<String, JsonObject>> { rank(it.first) }.thenBy { it.first })
            val (grades, others) = childrenFirst.partition { collectionOf(it.first) == SyncCollectionType.CriterionGrades.wireName }
            return RestorePlan(
                rows = grades + living.sortedWith(compareBy({ rank(it.first) }, { it.first })) + others,
                epoch = maxOf(epochOf(backup), epochOf(current), minEpoch - 1) + 1,
                terms = termsOf(backup).takeIf { termsOf(current) == null },
            )
        }

        fun rowsOf(account: JsonObject): Map<String, JsonObject> =
            (account["rows"] as? JsonObject).orEmpty().mapValues { (_, row) -> row.jsonObject }

        val JsonObject.isAlive: Boolean get() = "deletedAt" !in this

        private val JsonObject.revision: Long get() = getValue("rev").jsonPrimitive.long

        private fun parentsOf(row: JsonObject): List<String> = parentFields.mapNotNull { row[it]?.jsonPrimitive?.content }

        private fun hasKeptContent(row: JsonObject): Boolean =
            "v" in row && SyncCollectionType.entries.any { SyncBase.isKept(it) && row["c"] == JsonPrimitive(it.wireName) }

        /** Deleted rubrics and classes that a living evaluation needs, if both of its parents can live. */
        private fun returning(rows: Map<String, JsonObject>): Set<String> = rows.values
            .filter { it["c"] == JsonPrimitive(SyncCollectionType.Evaluations.wireName) && it.isAlive }
            .map(::parentsOf)
            .filter { parents -> parents.all { key -> rows[key]?.let { it.isAlive || hasKeptContent(it) } == true } }
            .flatten()
            .filterNotTo(mutableSetOf()) { rows.getValue(it).isAlive }

        /** Keys whose parents are alive too, and grades whose criterion the rubric has. */
        private fun survivors(rows: Map<String, JsonObject>): Set<String> {
            val alive = mutableSetOf<String>()
            val back = returning(rows)
            rows.entries.sortedWith(compareBy({ rank(it.key) }, { it.key })).forEach { (key, row) ->
                val hasParents = parentsOf(row).all { it in alive }
                if ((row.isAlive || key in back) && hasParents && hasCriterion(row, rows)) alive += key
            }
            return alive
        }

        private fun hasCriterion(row: JsonObject, rows: Map<String, JsonObject>): Boolean {
            if (row.getValue("c") != JsonPrimitive(SyncCollectionType.CriterionGrades.wireName)) return true
            val evaluation = rows.getValue(row.getValue("p2").jsonPrimitive.content)
            val rubric = rows.getValue(evaluation.getValue("p1").jsonPrimitive.content)
            val body = Json.parseToJsonElement(rubric.getValue("v").jsonObject.getValue("body").jsonPrimitive.content).jsonObject
            val leaves = body.getValue("criteria").jsonArray.map { it.jsonObject }.flatMap { criterion ->
                criterion["subCriteria"]?.jsonArray?.map { it.jsonObject }?.ifEmpty { null } ?: listOf(criterion)
            }
            return row.getValue("v").jsonObject.getValue("criterionId") in leaves.map { it.getValue("id") }
        }

        private fun living(row: JsonObject, rev: Long) = JsonObject(row - "deletedAt" + envelope(rev))

        /** A rubric or a class keeps its content. */
        private fun tombstone(row: JsonObject, rev: Long): JsonObject {
            val hasContent = hasKeptContent(row)
            val kept = row.filterKeys { it in setOf("c", "s") || (it == "v" && hasContent) }
            return JsonObject(kept + envelope(rev) + ("deletedAt" to SERVER_TIME))
        }

        private fun envelope(rev: Long): Map<String, JsonElement> =
            mapOf("rev" to JsonPrimitive(rev), "updatedAt" to SERVER_TIME, "by" to JsonPrimitive("restore"))

        private fun epochOf(account: JsonObject): Long {
            val meta = account["meta"] as? JsonObject ?: return 0
            val acks = (meta["acks"] as? JsonObject).orEmpty().values.map { it.jsonObject }
            return (acks + meta).mapNotNull { (it["epoch"] as? JsonPrimitive)?.long }.maxOrNull() ?: 0
        }

        private fun termsOf(account: JsonObject): JsonElement? = (account["meta"] as? JsonObject)?.get("terms")

        private fun collectionOf(key: String): String = key.substringBefore('~')

        private fun rank(key: String): Int = collections.indexOf(collectionOf(key))
    }
}
