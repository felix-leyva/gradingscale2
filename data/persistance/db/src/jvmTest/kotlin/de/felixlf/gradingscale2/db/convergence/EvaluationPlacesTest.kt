package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.ServerAccount
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.RowWrite
import de.felixlf.gradingscale2.entities.sync.SyncBatchEncoder
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncRowEncoder
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** Each place counts alone, and only with the rubric that is asked for. `d1` is the device that deletes. */
class EvaluationPlacesTest {
    private class Devices(val first: SyncWorld, val second: SyncWorld, val server: FakeConvergenceServer) {
        private val sut = EvaluationPlaces(listOf(first, second), server)

        suspend fun outside() = sut.outside("d1", "r1")

        suspend fun refusedDeletions() = sut.refusedDeletions("d1", "r1")

        fun putRubricOnServer(isDeleted: Boolean) {
            val content = if (isDeleted) "deletedAt" to JsonPrimitive(1) else "v" to JsonObject(emptyMap())
            server.fake.write("users/uid-1/rows/rubrics~r1", JsonObject(mapOf(content)))
        }

        fun putOnServer(id: String, rubricId: String, isDeleted: Boolean = false) {
            val row = JsonObject(rowOf(id, rubricId) + if (isDeleted) mapOf("deletedAt" to JsonPrimitive(1)) else emptyMap())
            server.fake.write("users/uid-1/rows/${keyOf(id)}", if (isDeleted) JsonObject(row - "v") else row)
        }
    }

    private fun placesTest(block: suspend Devices.() -> Unit) = SeedSuite.limited {
        val server = FakeConvergenceServer()
        SyncWorld.open(server.fake, deviceId = "d1").use { first ->
            SyncWorld.open(server.fake, deviceId = "d2").use { second -> Devices(first, second, server).block() }
        }
    }

    private suspend fun SyncWorld.store(id: String, rubricId: String) =
        driver.sql("INSERT INTO evaluation (id, rubric_id, name, class_id, sort_key) VALUES ('$id', '$rubricId', 'Exam', 'k1', 1)")

    private suspend fun SyncWorld.park(id: String, row: JsonObject) =
        driver.sql("INSERT INTO sync_parked VALUES ('${keyOf(id)}', 1, '$row', 'MISSING_PARENT', '7')")

    private suspend fun SyncWorld.freeze(vararg evaluations: SyncItem.Evaluation) {
        val rows = evaluations.map { RowWrite.Upsert(checkNotNull(SyncRowEncoder.encode(it).getOrNull()), rev = 1) }
        val gone = RowWrite.Tombstone(keyOf("gone"), SyncCollectionType.Evaluations, rev = 2)
        val batch = SyncBatchEncoder.batch(currentDeviceId, "b", 1, 1, false, (rows + gone).toImmutableList())
        driver.sql("INSERT INTO sync_batch (id, seq, body) VALUES ('b', 1, '${batch.body}')")
    }

    @Test
    fun nothing_anywhere() = placesTest { assertEquals(emptySet(), outside()) }

    @Test
    fun the_tables_of_another_device() = placesTest {
        listOf(first, second).forEach { it.driver.sql("PRAGMA foreign_keys = OFF") }
        first.store("own", "r1")
        second.store("other", "r2")
        second.store("here", "r1")
        assertEquals(setOf("here"), outside())
    }

    @Test
    fun a_parked_row_of_another_device() = placesTest {
        first.park("own", rowOf("own", "r1"))
        second.park("other", rowOf("other", "r2"))
        second.park("gone", JsonObject(rowOf("gone", "r1") - "v" + ("deletedAt" to JsonPrimitive(1))))
        second.park("here", rowOf("here", "r1"))
        assertEquals(setOf("here"), outside())
    }

    @Test
    fun an_open_batch_of_another_device() = placesTest {
        first.freeze(evaluation("own", "r1"))
        second.freeze(evaluation("other", "r2"), evaluation("here/1", "r1"))
        assertEquals(setOf("here/1"), outside())
    }

    @Test
    fun a_living_row_of_the_server() = placesTest {
        putOnServer("other", "r2")
        putOnServer("gone", "r1", isDeleted = true)
        putOnServer("here", "r1")
        assertEquals(setOf("here"), outside())
    }

    private suspend fun SyncWorld.note(id: String, status: String, error: String?, collection: String = "evaluations") = driver.sql(
        "INSERT INTO syncable (collection, k1, status, last_error, created_at) " +
            "VALUES ('$collection', '$id', '$status', ${error?.let { "'$it'" }}, 1)",
    )

    /** The server has all of them alive with this rubric, unless the name says otherwise. */
    private suspend fun Devices.deleteMany() {
        first.driver.sql("PRAGMA foreign_keys = OFF")
        first.note("failed", "FAILED", "REFUSED_DELETE")
        first.note("again", "PENDING", "REFUSED_DELETE")
        first.note("for good", "PENDING", "REFUSED")
        first.note("waits", "PENDING", null)
        first.note("on its way", "SENDING", "REFUSED_DELETE")
        first.note("student", "FAILED", "REFUSED_DELETE", collection = "students")
        first.store("edited", "r1")
        first.note("edited", "FAILED", "REFUSED_UPSERT")
        second.note("of another device", "FAILED", "REFUSED_DELETE")
        listOf("other rubric", "gone", "not there").forEach { first.note(it, "FAILED", "REFUSED_DELETE") }
        listOf("failed", "again", "for good", "waits", "on its way", "student", "edited", "of another device", "no entry")
            .forEach { putOnServer(it, "r1") }
        putOnServer("other rubric", "r2")
        putOnServer("gone", "r1", isDeleted = true)
    }

    @Test
    fun a_refused_deletion_counts_while_the_rubric_is_dead_and_the_evaluation_lives() = placesTest {
        deleteMany()
        assertEquals(emptySet(), refusedDeletions(), "the server never had the rubric")
        putRubricOnServer(isDeleted = false)
        assertEquals(emptySet(), refusedDeletions(), "the rubric lives")
        putRubricOnServer(isDeleted = true)
        assertEquals(setOf("failed", "again", "for good"), refusedDeletions())
    }

    private companion object {
        fun keyOf(id: String) = ServerAccount.encoded(SyncCollectionType.Evaluations, id)

        fun evaluation(id: String, rubricId: String) = SyncItem.Evaluation(id, rubricId, "Exam", "k1", sortKey = 1)

        fun rowOf(id: String, rubricId: String): JsonObject {
            val row = SyncRowEncoder.encode(evaluation(id, rubricId)).getOrNull()
            return JsonObject(checkNotNull(row).fields)
        }
    }
}
