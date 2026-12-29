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

    private fun publish(share: PreparedShare, waitsForReview: Boolean, isNew: Boolean = false) =
        SharedRequests.publish(share, uid = "u1", waitsForReview, Sharer(SharingFixtures.code, isNew), rulesVersion = 3)

    private fun JsonObject.node(path: String): JsonObject = getValue(path).jsonObject

    @Test
    fun a_confirmed_account_publishes_into_the_index() {
        val body = publish(SharingFixtures.prepared(), waitsForReview = false)

        assertEquals(setOf("items/$id", "index/rubrics/$id", "owners/$id", "byOwner/u1/$id", "rate/u1", "terms/u1"), body.keys)
        val item = body.node("items/$id")
        assertEquals(setOf("type", "meta", "payload", "v", "createdAt", "listed"), item.keys)
        assertEquals(JsonPrimitive(true), item["listed"])
        assertEquals(serverTime, item["createdAt"])
        assertEquals(
            setOf("country", "name", "language", "city", "subject", "sharedBy", "by", "criteriaCount", "levelCount"),
            item.node("meta").keys,
        )
        assertEquals("2", item.node("meta").getValue("criteriaCount").jsonPrimitive.content)
        assertEquals("2", item.node("meta").getValue("levelCount").jsonPrimitive.content)
        assertEquals(
            setOf(
                "country", "name", "by", "city", "subject", "nameKey", "cityKey", "subjectKey", "count", "levelCount", "createdAt",
            ),
            body.node("index/rubrics/$id").keys,
        )
        assertEquals("munchen", body.node("index/rubrics/$id").getValue("cityKey").jsonPrimitive.content)
        assertEquals(setOf("type", "country", "name", "city", "createdAt"), body.node("byOwner/u1/$id").keys)
        assertEquals(JsonPrimitive("u1"), body["owners/$id"])
        assertEquals(JsonObject(mapOf("at" to serverTime, "id" to JsonPrimitive(id))), body["rate/u1"])
    }

    @Test
    fun the_item_and_its_search_entry_carry_the_code_and_the_acceptance_the_asked_version() {
        val code = JsonPrimitive(SharingFixtures.code.value)

        val listed = publish(SharingFixtures.prepared(), waitsForReview = false)
        val waiting = publish(SharingFixtures.prepared(), waitsForReview = true)

        assertEquals(code, listed.node("items/$id").node("meta")["by"])
        assertEquals(code, listed.node("index/rubrics/$id")["by"])
        assertEquals(code, waiting.node("pending/$id")["by"])
        assertEquals(JsonObject(mapOf("v" to JsonPrimitive(3), "at" to serverTime)), listed["terms/u1"])
    }

    @Test
    fun only_a_new_code_is_claimed() {
        val code = SharingFixtures.code.value
        val known = publish(SharingFixtures.prepared(), waitsForReview = false)

        val first = publish(SharingFixtures.prepared(), waitsForReview = false, isNew = true)

        assertEquals(mapOf("publishers/u1" to JsonPrimitive(code), "publisherUids/$code" to JsonPrimitive("u1")), first - known.keys)
        assertEquals(known, JsonObject(first.filterKeys { it in known }))
    }

    @Test
    fun a_report_of_the_person_names_the_code() {
        val body = SharedRequests.reportPerson("u1", SharingFixtures.id, SharingFixtures.code, ReportReason.Offensive)

        val report = mapOf("by" to JsonPrimitive(SharingFixtures.code.value), "reason" to JsonPrimitive("offensive"), "at" to serverTime)
        assertEquals(JsonObject(mapOf("personReports/$id/u1" to JsonObject(report))), body)
    }

    @Test
    fun retiring_removes_the_nodes_of_the_account_and_keeps_the_code_taken() {
        val expected = mapOf(
            "publishers/u1" to JsonNull,
            "publisherUids/${SharingFixtures.code.value}" to JsonPrimitive("retired"),
            "terms/u1" to JsonNull,
        )

        assertEquals(JsonObject(expected), SharedRequests.retire("u1", SharingFixtures.code))
        assertEquals(JsonObject(mapOf("terms/u1" to JsonNull)), SharedRequests.retire("u1", code = null))
    }

    @Test
    fun a_share_which_waits_for_review_goes_to_pending_and_is_not_listed() {
        val body = publish(SharingFixtures.prepared(), waitsForReview = true)

        assertEquals(setOf("items/$id", "pending/$id", "owners/$id", "byOwner/u1/$id", "rate/u1", "terms/u1"), body.keys)
        assertEquals(JsonPrimitive(false), body.node("items/$id")["listed"])
        assertEquals(JsonPrimitive("rubrics"), body.node("pending/$id")["type"])
    }

    @Test
    fun fields_without_a_value_are_not_sent() {
        val bare = SharingFixtures.prepared(SharingFixtures.scaleContent, ShareMeta(country = "DE", name = "Scale"))

        val body = publish(bare, waitsForReview = false)

        assertEquals(setOf("country", "name", "by", "gradeCount"), body.node("items/$id").node("meta").keys)
        assertEquals(setOf("country", "name", "by", "nameKey", "count", "createdAt"), body.node("index/gradeScales/$id").keys)
        assertEquals(setOf("type", "country", "name", "createdAt"), body.node("byOwner/u1/$id").keys)
    }

    @Test
    fun a_one_per_grade_rubric_counts_the_grades_as_levels() {
        val three = SharingFixtures.onePerGradeContent
        val body = publish(SharingFixtures.prepared(three), waitsForReview = false)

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
