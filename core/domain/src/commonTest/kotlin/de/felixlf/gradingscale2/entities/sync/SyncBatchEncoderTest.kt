package de.felixlf.gradingscale2.entities.sync

import arrow.core.None
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SyncBatchEncoderTest {
    private val now = """{".sv":"timestamp"}"""
    private val grade = SyncFixtures.encoded(SyncFixtures.grade)
    private val keptClass = buildJsonObject {
        put("id", "c1")
        put("name", "9b")
    }
    private val keptRubric = buildJsonObject {
        put("id", "r1")
        put("body", "{}")
    }

    private fun json(body: String) = Json.parseToJsonElement(body)

    @Test
    fun upsertsAreFieldPathsAndTombstonesWholeRows() {
        val batch = SyncBatchEncoder.batch(
            deviceId = "phone",
            id = "batch-7",
            seq = 7,
            epoch = 3,
            createsEpoch = false,
            rows = persistentListOf(
                RowWrite.Upsert(grade, rev = 4),
                RowWrite.Tombstone("students~s1", SyncCollectionType.Students, rev = 2),
                RowWrite.Tombstone("classes~c1", SyncCollectionType.Classes, rev = 5, keptContent = keptClass),
                RowWrite.Tombstone("rubrics~r1", SyncCollectionType.Rubrics, rev = 3, keptContent = keptRubric),
                RowWrite.Tombstone("rubrics~r2", SyncCollectionType.Rubrics, rev = 3),
            ),
        )

        val expected = """
            {
              "meta/lastWrite": $now,
              "meta/acks/phone/seq": 7,
              "meta/acks/phone/at": $now,
              "meta/acks/phone/epoch": 3,
              "meta/acks/phone/batch": "batch-7",
              "rows/grades~g-1/c": "grades",
              "rows/grades~g-1/s": 1,
              "rows/grades~g-1/deletedAt": null,
              "rows/grades~g-1/p1": "gradeScales~de-1-6",
              "rows/grades~g-1/p2": null,
              "rows/grades~g-1/p3": null,
              "rows/grades~g-1/rev": 4,
              "rows/grades~g-1/updatedAt": $now,
              "rows/grades~g-1/by": "phone",
              "rows/grades~g-1/v/id": "g-1",
              "rows/grades~g-1/v/name": "1",
              "rows/grades~g-1/v/percentage": 0.875,
              "rows/grades~g-1/v/scaleId": "de-1-6",
              "rows/grades~g-1/v/sortKey": 2,
              "rows/students~s1": {"c":"students","s":1,"rev":2,"updatedAt":$now,"deletedAt":$now,"by":"phone"},
              "rows/classes~c1": {"c":"classes","s":1,"rev":5,"updatedAt":$now,"deletedAt":$now,"by":"phone","v":{"id":"c1","name":"9b"}},
              "rows/rubrics~r1": {"c":"rubrics","s":1,"rev":3,"updatedAt":$now,"deletedAt":$now,"by":"phone","v":{"id":"r1","body":"{}"}},
              "rows/rubrics~r2": {"c":"rubrics","s":1,"rev":3,"updatedAt":$now,"deletedAt":$now,"by":"phone"}
            }
        """
        assertEquals(json(expected), json(batch.body))
        assertEquals("batch-7", batch.id)
        assertEquals(7, batch.seq)
    }

    @Test
    fun onlyTheFirstBatchCreatesTheEpoch() {
        val body = SyncBatchEncoder.batch("phone", "b", 1, epoch = 1, createsEpoch = true, rows = persistentListOf()).body

        assertEquals(JsonPrimitive(1), (json(body) as JsonObject)["meta/epoch"])
    }

    @Test
    fun aBurnNamesItselfAndHasNoRowsAndNoDoorbell() {
        val burn = SyncBatchEncoder.burn("phone", batchOf(seq = 9), epoch = 2)

        assertEquals(
            json(
                """{"meta/acks/phone/seq": 9, "meta/acks/phone/at": $now, "meta/acks/phone/epoch": 2,
                    "meta/acks/phone/batch": "burn-b9"}""",
            ),
            json(burn.body),
        )
        assertEquals("burn-b9", burn.id)
        assertEquals(9, burn.seq)
    }

    @Test
    fun aBurnBeforeTheAccountHasAnEpochNamesNone() {
        assertEquals(
            json("""{"meta/acks/phone/seq": 2, "meta/acks/phone/at": $now, "meta/acks/phone/batch": "burn-b2"}"""),
            json(SyncBatchEncoder.burn("phone", batchOf(seq = 2), epoch = null).body),
        )
    }

    private fun batchOf(seq: Long) = FrozenBatch(id = "b$seq", seq = seq, body = "{}")

    @Test
    fun aDeviceIdWhichCannotBeAKeyIsRefused() {
        listOf("", "42", "a/b", "a.b", "a b", "ä").forEach { deviceId ->
            assertFailsWith<IllegalArgumentException>(deviceId) { SyncBatchEncoder.burn(deviceId, batchOf(seq = 1), null) }
            assertFailsWith<IllegalArgumentException>(deviceId) {
                SyncBatchEncoder.batch(deviceId, "b", 1, 1, false, persistentListOf())
            }
        }
        SyncBatchEncoder.burn("4a_-", batchOf(seq = 1), null)
    }

    @Test
    fun aRowTwiceOrContentOnATombstoneThatKeepsNoneIsAMistake() {
        assertFailsWith<IllegalArgumentException> {
            SyncBatchEncoder.batch(
                "phone",
                "b",
                1,
                1,
                false,
                persistentListOf(RowWrite.Upsert(grade, 1), RowWrite.Tombstone(grade.key, SyncCollectionType.Grades, 2)),
            )
        }
        val withoutContent = SyncCollectionType.entries - setOf(SyncCollectionType.Rubrics, SyncCollectionType.Classes)
        withoutContent.forEach { collection ->
            assertFailsWith<IllegalArgumentException>("$collection") {
                RowWrite.Tombstone("x", collection, rev = 2, keptContent = keptClass)
            }
        }
    }

    @Test
    fun a_body_is_read_back_row_by_row() {
        val sentRows = SyncFixtures.allItems.filterNot { SyncBase.isKept(it.key.collection) }.map { SyncFixtures.encoded(it) }
        val rows = sentRows.map { RowWrite.Upsert(it, rev = 1) } +
            RowWrite.Tombstone("classes~c1", SyncCollectionType.Classes, rev = 5, keptContent = keptClass) +
            RowWrite.Tombstone("classes~c2", SyncCollectionType.Classes, rev = 5) +
            RowWrite.Tombstone("rubrics~r1", SyncCollectionType.Rubrics, rev = 5, keptContent = keptRubric) +
            RowWrite.Tombstone("students~s1", SyncCollectionType.Students, rev = 2)
        val batch = SyncBatchEncoder.batch("phone", "b", 1, epoch = 1, createsEpoch = false, rows = rows.toImmutableList())

        val body = assertNotNull(SyncBatchEncoder.read(batch.body).getOrNull())

        sentRows.forEach { assertEquals(it.fields["v"], body.contentOf(it.key), it.key) }
        assertEquals(keptClass, body.contentOf("classes~c1"))
        assertEquals(keptRubric, body.contentOf("rubrics~r1"))
        listOf("classes~c2", "students~s1", "students~s2").forEach { assertNull(body.contentOf(it), it) }
    }

    @Test
    fun a_body_tells_whether_it_creates_the_epoch() = listOf(true, false).forEach { createsEpoch ->
        val batch = SyncBatchEncoder.batch("phone", "b", 1, epoch = 1, createsEpoch = createsEpoch, rows = persistentListOf())
        assertEquals(createsEpoch, SyncBatchEncoder.read(batch.body).getOrNull()?.createsEpoch)
    }

    @Test
    fun a_damaged_body_is_no_exception() =
        listOf("", "{", "[]", "null").forEach { assertEquals(None, SyncBatchEncoder.read(it), it) }

    @Test
    fun the_size_of_a_row_is_what_it_adds_to_the_body_in_bytes() {
        fun bodySize(rows: List<RowWrite>) =
            SyncBatchEncoder.batch("phone", "b", 1, 1, false, rows.toImmutableList()).body.encodeToByteArray().size
        listOf(
            RowWrite.Upsert(SyncFixtures.encoded(SyncFixtures.student.copy(name = "Zoë Ünal 9️⃣")), rev = 1),
            RowWrite.Tombstone("classes~c1", SyncCollectionType.Classes, rev = 5, keptContent = keptClass),
        ).forEach { row ->
            // The row alone has two braces, in the body it has one comma
            assertEquals(bodySize(listOf(row)) - bodySize(emptyList()) + 1, SyncBatchEncoder.sizeOf(row, "phone"), row.key)
        }
    }
}
