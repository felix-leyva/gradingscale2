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
