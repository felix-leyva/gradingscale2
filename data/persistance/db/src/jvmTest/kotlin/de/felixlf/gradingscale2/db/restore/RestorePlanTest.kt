package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.db.restore.RestorePlan.Companion.isAlive
import de.felixlf.gradingscale2.sync.RoundResult
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** The files that `firebase/review/test/restorePlan.test.mjs` holds the script to. */
class RestorePlanTest {
    private fun fixture(name: String): JsonObject =
        Json.parseToJsonElement(File("../../../core/domain/src/jvmTest/resources/sync/restore/$name.json").readText()).jsonObject

    private val expected = fixture("expected")
    private val expectedRows = RestorePlan.rowsOf(expected)

    @Test
    fun the_restore_of_these_tests_writes_what_the_script_writes() {
        val plan = RestorePlan.of(fixture("backup"), fixture("current"))

        assertEquals(expectedRows.keys.toList(), plan.rows.map { it.first })
        assertEquals(expectedRows, plan.rows.toMap())
        assertEquals(expected["epoch"], plan.toEpoch())
    }

    /** The same case as in the tests of the script. */
    @Test
    fun a_deleted_rubric_or_class_with_content_that_an_evaluation_names_counts_as_alive() {
        val backup = fixture("backup")
        val rows = RestorePlan.rowsOf(backup)
        fun restoredWithout(vararg keys: String, isContentKept: Boolean = true): Map<String, JsonObject> {
            val gone = keys.associateWith { key ->
                JsonObject(rows.getValue(key).filterKeys { isContentKept || it != "v" } + ("deletedAt" to JsonPrimitive(5)))
            }
            return RestorePlan.of(JsonObject(backup + ("rows" to JsonObject(rows + gone))), fixture("current")).rows.toMap()
        }

        assertEquals(expectedRows, restoredWithout("rubrics~r1"))
        assertEquals(expectedRows, restoredWithout("rubrics~r1", "classes~k1"))
        val bare = restoredWithout("rubrics~r1", isContentKept = false)
        assertEquals(true, expectedRows.getValue("evaluations~e1").isAlive)
        listOf("rubrics~r1", "evaluations~e1").forEach { assertEquals(false, bare.getValue(it).isAlive, it) }
    }

    /** The same rule as in the tests of the script. */
    @Test
    fun accepted_terms_come_back_only_if_the_account_has_none() {
        fun JsonObject.accepting(version: Int): JsonObject {
            val terms = JsonObject(mapOf("v" to JsonPrimitive(version), "at" to JsonPrimitive(7)))
            return JsonObject(this + ("meta" to JsonObject(getValue("meta").jsonObject + ("terms" to terms))))
        }
        val (backup, current) = fixture("backup") to fixture("current")
        val accepted = backup.accepting(1)

        assertEquals(accepted.getValue("meta").jsonObject["terms"], RestorePlan.of(accepted, current).terms)
        assertEquals(accepted.getValue("meta").jsonObject["terms"], RestorePlan.of(accepted, JsonObject(emptyMap())).terms)
        assertEquals(null, RestorePlan.of(accepted, current.accepting(2)).terms)
        assertEquals(null, RestorePlan.of(backup, current).terms)
    }

    /** One device had synced, the other one is new. Neither has anything to say about the restored rows. */
    @Test
    fun devices_have_exactly_the_restored_rows_afterwards() = runBlocking {
        SyncWorld.open(deviceId = "phone").use { phone ->
            phone.server.write("users/${phone.uid}", fixture("current"))
            assertEquals(RoundResult.Done, phone.roundWith())
            phone.assertInSync()

            AccountRestore(FakeAccountAdmin(phone.server), phone.uid).run(fixture("backup"))

            SyncWorld.open(phone.server, phone.uid, deviceId = "laptop").use { laptop ->
                listOf(phone, laptop).forEach { device ->
                    assertEquals(RoundResult.Done, device.roundWith(), device.deviceId)
                    device.assertInSync(device.deviceId)
                }
            }
            val rows = RestorePlan.rowsOf(phone.server.read("users/${phone.uid}").jsonObject)
            assertEquals(contentOf(expectedRows), contentOf(rows))
        }
    }

    /**
     * The living rows, without who wrote one and when. The files have a graded pupil who is no member of the class any more, and
     * whose roster row does not say so: each device sets that right, before and after a restore.
     */
    private fun contentOf(rows: Map<String, JsonObject>): Map<String, JsonElement> =
        rows.filterValues { it.isAlive }.mapValues { (key, row) -> if (key.startsWith("rosterRows~")) JsonNull else row.getValue("v") }

    private fun RestorePlan.toEpoch(): JsonElement = Json.parseToJsonElement("$epoch")
}
