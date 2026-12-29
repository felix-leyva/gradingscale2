package de.felixlf.gradingscale2.entities.sharing

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedRequestsTest {
    private val id = SharingFixtures.id.value
    private val serverTime = JsonObject(mapOf(".sv" to JsonPrimitive("timestamp")))

    private fun JsonObject.node(path: String): JsonObject = getValue(path).jsonObject

    @Test
    fun a_confirmed_account_publishes_into_the_index() {
        val body = SharedRequests.publish(SharingFixtures.prepared(), uid = "u1", waitsForReview = false)

        assertEquals(setOf("items/$id", "index/rubrics/$id", "owners/$id", "byOwner/u1/$id", "rate/u1"), body.keys)
        val item = body.node("items/$id")
        assertEquals(setOf("type", "meta", "payload", "v", "createdAt", "listed"), item.keys)
        assertEquals(JsonPrimitive(true), item["listed"])
        assertEquals(serverTime, item["createdAt"])
        assertEquals(
            setOf("country", "name", "language", "city", "subject", "sharedBy", "criteriaCount", "levelCount"),
            item.node("meta").keys,
        )
        assertEquals("2", item.node("meta").getValue("criteriaCount").jsonPrimitive.content)
        assertEquals("2", item.node("meta").getValue("levelCount").jsonPrimitive.content)
        assertEquals(
            setOf(
                "country", "name", "city", "subject", "nameKey", "cityKey", "subjectKey", "count", "levelCount", "createdAt",
            ),
            body.node("index/rubrics/$id").keys,
        )
        assertEquals("munchen", body.node("index/rubrics/$id").getValue("cityKey").jsonPrimitive.content)
        assertEquals(setOf("type", "country", "name", "city", "createdAt"), body.node("byOwner/u1/$id").keys)
        assertEquals(JsonPrimitive("u1"), body["owners/$id"])
        assertEquals(JsonObject(mapOf("at" to serverTime, "id" to JsonPrimitive(id))), body["rate/u1"])
    }

    @Test
    fun a_share_which_waits_for_review_goes_to_pending_and_is_not_listed() {
        val body = SharedRequests.publish(SharingFixtures.prepared(), uid = "u1", waitsForReview = true)

        assertEquals(setOf("items/$id", "pending/$id", "owners/$id", "byOwner/u1/$id", "rate/u1"), body.keys)
        assertEquals(JsonPrimitive(false), body.node("items/$id")["listed"])
        assertEquals(JsonPrimitive("rubrics"), body.node("pending/$id")["type"])
    }

    @Test
    fun fields_without_a_value_are_not_sent() {
        val bare = SharingFixtures.prepared(SharingFixtures.scaleContent, ShareMeta(country = "DE", name = "Scale"))

        val body = SharedRequests.publish(bare, uid = "u1", waitsForReview = false)

        assertEquals(setOf("country", "name", "gradeCount"), body.node("items/$id").node("meta").keys)
        assertEquals(setOf("country", "name", "nameKey", "count", "createdAt"), body.node("index/gradeScales/$id").keys)
        assertEquals(setOf("type", "country", "name", "createdAt"), body.node("byOwner/u1/$id").keys)
    }

    @Test
    fun a_one_per_grade_rubric_counts_the_grades_as_levels() {
        val three = SharingFixtures.onePerGradeContent
        val body = SharedRequests.publish(SharingFixtures.prepared(three), uid = "u1", waitsForReview = false)

        assertEquals(JsonPrimitive(three.scale.grades.size), body.node("items/$id").node("meta")["levelCount"])
    }

    @Test
    fun removing_names_every_place_of_a_share() {
        val all = setOf(
            "items/$id",
            "index/gradeScales/$id",
            "index/rubrics/$id",
            "pending/$id",
            "owners/$id",
            "byOwner/u1/$id",
        )

        assertEquals(JsonObject(all.associateWith { JsonNull }), SharedRequests.removal("u1", SharingFixtures.id))
        assertEquals(all - "items/$id", SharedRequests.leftovers("u1", SharingFixtures.id).keys)
        assertEquals(setOf("byOwner/u1/$id"), SharedRequests.ownListEntry("u1", SharingFixtures.id).keys)
    }

    /** Every line as it was read, and for each item all three paths in the same body. */
    @Test
    fun a_hand_over_moves_each_item_and_copies_its_line() {
        val other = checkNotNull(ShareId.parseOrNull("B".repeat(22)))
        val line = JsonObject(mapOf("name" to JsonPrimitive("Oral exam"), "createdAt" to JsonPrimitive(1735300000000)))
        val second = JsonObject(mapOf("name" to JsonPrimitive("Essay")))

        val body = SharedRequests.handOver("anonymous", "u1", mapOf(SharingFixtures.id to line, other to second))

        assertEquals(
            mapOf(
                "owners/$id" to JsonPrimitive("u1"),
                "byOwner/anonymous/$id" to JsonNull,
                "byOwner/u1/$id" to line,
                "owners/${other.value}" to JsonPrimitive("u1"),
                "byOwner/anonymous/${other.value}" to JsonNull,
                "byOwner/u1/${other.value}" to second,
            ),
            body.toMap(),
        )
    }
}
