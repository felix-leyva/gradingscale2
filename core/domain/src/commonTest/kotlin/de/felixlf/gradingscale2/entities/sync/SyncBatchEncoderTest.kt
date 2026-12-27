package de.felixlf.gradingscale2.entities.sync

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SyncBatchEncoderTest {
    private val now = """{".sv":"timestamp"}"""
    private val grade = SyncFixtures.encoded(SyncFixtures.grade)
    private val keptClass = buildJsonObject {
        put("id", "c1")
        put("name", "9b")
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
              "rows/classes~c1": {"c":"classes","s":1,"rev":5,"updatedAt":$now,"deletedAt":$now,"by":"phone","v":{"id":"c1","name":"9b"}}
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
    fun aBurnHasNoRowsNoBatchAndNoDoorbell() {
        assertEquals(
            json("""{"meta/acks/phone/seq": 9, "meta/acks/phone/at": $now, "meta/acks/phone/epoch": 2}"""),
            json(SyncBatchEncoder.burn("phone", seq = 9, epoch = 2).body),
        )
        assertEquals(
            json("""{"meta/acks/phone/seq": 2, "meta/acks/phone/at": $now}"""),
            json(SyncBatchEncoder.burn("phone", seq = 2, epoch = null).body),
        )
    }

    @Test
    fun aDeviceIdWhichCannotBeAKeyIsRefused() {
        listOf("", "42", "a/b", "a.b", "a b", "ä").forEach { deviceId ->
            assertFailsWith<IllegalArgumentException>(deviceId) { SyncBatchEncoder.burn(deviceId, 1, null) }
            assertFailsWith<IllegalArgumentException>(deviceId) {
                SyncBatchEncoder.batch(deviceId, "b", 1, 1, false, persistentListOf())
            }
        }
        SyncBatchEncoder.burn("4a_-", 1, null)
    }

    @Test
    fun aRowTwiceOrContentOnAnotherTombstoneThanAClassIsAMistake() {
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
        assertFailsWith<IllegalArgumentException> {
            RowWrite.Tombstone("students~s1", SyncCollectionType.Students, rev = 2, keptContent = keptClass)
        }
    }
}
