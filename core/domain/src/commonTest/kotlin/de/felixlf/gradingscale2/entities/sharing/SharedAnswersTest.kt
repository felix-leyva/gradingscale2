package de.felixlf.gradingscale2.entities.sharing

import arrow.core.left
import arrow.core.right
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SharedAnswersTest {
    private val id = SharingFixtures.id

    private val item = buildJsonObject {
        put("type", "rubrics")
        putJsonObject("meta") {
            put("country", "DE")
            put("name", "Oral exam")
            put("by", SharingFixtures.code.value)
        }
        put("payload", SharedPayloadCodec.encode(SharingFixtures.rubricContent))
        put("v", 1)
        put("createdAt", 1_782_400_000_000)
        put("listed", true)
    }

    private fun read(vararg changed: Pair<String, JsonElement>) = SharedAnswers.item(id, JsonObject(item + changed))

    @Test
    fun an_item_is_read() {
        val expected = SharedItem(
            id = id,
            meta = ShareMeta("DE", "Oral exam"),
            content = SharingFixtures.rubricContent,
            createdAt = 1_782_400_000_000,
            listed = true,
            by = SharingFixtures.code,
        )

        assertEquals(expected.right(), read())
        assertEquals(expected.right(), read("curated" to JsonPrimitive(true)))
        assertEquals(expected.copy(listed = false).right(), read("listed" to JsonPrimitive(false)))
    }

    @Test
    fun no_item_is_not_found() {
        assertEquals(SharingError.NotFound.left(), SharedAnswers.item(id, JsonNull))
    }

    @Test
    fun a_newer_version_or_type_needs_a_newer_app_whatever_the_payload_is() {
        assertEquals(SharingError.NewerApp.left(), read("v" to JsonPrimitive(2), "payload" to JsonPrimitive("future")))
        assertEquals(SharingError.NewerApp.left(), read("type" to JsonPrimitive("checklists")))
    }

    @Test
    fun a_damaged_item_is_unreadable() {
        listOf(
            read("payload" to JsonPrimitive("{}")),
            read("payload" to JsonNull),
            read("v" to JsonPrimitive("1")),
            read("meta" to JsonObject(mapOf("name" to JsonPrimitive("no country"), "by" to JsonPrimitive(SharingFixtures.code.value)))),
            read("meta" to JsonObject(mapOf("country" to JsonPrimitive("DE"), "name" to JsonPrimitive("no code")))),
            read("meta" to JsonPrimitive("text")),
            read("createdAt" to JsonNull),
            read("type" to JsonPrimitive(1)),
            SharedAnswers.item(id, JsonPrimitive("text")),
        ).forEach { assertEquals(SharingError.Unreadable.left(), it) }
    }

    @Test
    fun entries_come_newest_first_and_damaged_ones_are_left_out() {
        val by = "\"by\":\"${SharingFixtures.code.value}\""
        val answer = Json.parseToJsonElement(
            """
            {
              "BBBBBBBBBBBBBBBBBBBBBB": {$by,"country":"DE","name":"Old","createdAt":1,"nameKey":"stale"},
              "too-short": {$by,"country":"DE","name":"Bad id","createdAt":9},
              "CCCCCCCCCCCCCCCCCCCCCC": {$by,"country":"DE","createdAt":9},
              "DDDDDDDDDDDDDDDDDDDDDD": "text",
              "HHHHHHHHHHHHHHHHHHHHHH": {"country":"DE","name":"No code","createdAt":9},
              "IIIIIIIIIIIIIIIIIIIIII": {"by":"too-short","country":"DE","name":"Bad code","createdAt":9},
              "FFFFFFFFFFFFFFFFFFFFFF": {$by,"name":"No country","createdAt":9},
              "GGGGGGGGGGGGGGGGGGGGGG": {$by,"country":"DE","name":"No time"},
              "EEEEEEEEEEEEEEEEEEEEEE": {$by,"country":"DE","name":"Tie B","createdAt":2},
              "AAAAAAAAAAAAAAAAAAAAAA": {$by,"country":"DE","name":"Tie A","city":"Köln","createdAt":2,"count":3,"levelCount":4}
            }
            """,
        )

        val entries = SharedAnswers.entries(SharedType.Rubrics, answer)

        assertEquals(listOf("Tie A", "Tie B", "Old"), entries.map { it.name })
        val first = entries.first()
        assertEquals(SharingFixtures.code, first.by)
        assertEquals("koln", first.cityKey)
        assertEquals(3, first.count)
        assertEquals(4, first.levelCount)
        assertEquals("old", entries.last().nameKey)
        assertNull(entries.last().city)
    }

    @Test
    fun own_shares_are_those_still_online_newest_first_and_damaged_lines_are_left_out() {
        val line = { name: String, type: String, createdAt: Int ->
            """{"type":"$type","country":"DE","name":"$name","createdAt":$createdAt}"""
        }
        val answer = Json.parseToJsonElement(
            """
            {
              "too-short": ${line("Bad id", "rubrics", 9)},
              "CCCCCCCCCCCCCCCCCCCCCC": {"type":"rubrics","country":"DE","createdAt":9},
              "DDDDDDDDDDDDDDDDDDDDDD": "text",
              "FFFFFFFFFFFFFFFFFFFFFF": ${line("Unknown type", "checklists", 9)},
              "GGGGGGGGGGGGGGGGGGGGGG": ${line("Gone", "rubrics", 9)},
              "HHHHHHHHHHHHHHHHHHHHHH": ${line("Old", "gradeScales", 1)},
              "EEEEEEEEEEEEEEEEEEEEEE": ${line("Tie B", "rubrics", 2)},
              "AAAAAAAAAAAAAAAAAAAAAA": {"type":"rubrics","country":"DE","city":"Köln","name":"Tie A","createdAt":2}
            }
            """,
        )
        val ids = SharedAnswers.ownIds(answer)
        val listedById = ids.filterNot { it.value.startsWith("G") }.associateWith { !it.value.startsWith("E") }

        val shares = SharedAnswers.ownShares(answer, listedById)

        assertEquals(7, ids.size)
        assertEquals(listOf("Tie A", "Tie B", "Old"), shares.map { it.name })
        assertEquals(listOf(false, true, false), shares.map { it.waitsForReview })
        assertEquals("Köln", shares.first().city)
        assertNull(shares.last().city)
        assertEquals(SharedType.GradeScales, shares.last().type)
    }

    @Test
    fun an_empty_answer_has_no_entries_and_no_newest_time() {
        assertEquals(emptyList(), SharedAnswers.entries(SharedType.Rubrics, JsonNull))
        assertNull(SharedAnswers.newestCreatedAt(JsonNull))
        assertEquals(
            7L,
            SharedAnswers.newestCreatedAt(Json.parseToJsonElement("""{"a":{"createdAt":7},"b":{"createdAt":3},"c":{}}""")),
        )
    }
}
