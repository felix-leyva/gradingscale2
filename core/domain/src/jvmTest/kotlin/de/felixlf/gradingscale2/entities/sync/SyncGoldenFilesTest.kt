package de.felixlf.gradingscale2.entities.sync

import arrow.core.right
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * `sync/v1/` holds what schema 1 rows look like on the server, written by hand. A released version's files never
 * change: other installs still read and write them. A new schema gets a new folder.
 */
class SyncGoldenFilesTest {

    private val writeFields = setOf("rev", "updatedAt", "by")

    private data class GoldenRow(val rowKey: String, val row: JsonObject)

    private fun golden(name: String): GoldenRow {
        val text = assertNotNull(javaClass.getResource("/sync/v1/$name.json"), name).readText()
        val entry = Json.parseToJsonElement(text).jsonObject.entries.single()
        return GoldenRow(entry.key, entry.value.jsonObject)
    }

    /** The server keeps no `null`, so the files hold none. */
    private fun asStored(fields: JsonObject): JsonObject = JsonObject(
        fields.filterValues { it !is JsonNull }.mapValues { (_, value) -> if (value is JsonObject) asStored(value) else value },
    )

    @Test
    fun there_is_a_file_per_collection_and_each_reads_and_writes_as_it_is() {
        SyncFixtures.allItems.forEach { item ->
            val name = item.key.collection.wireName
            val (rowKey, row) = golden(name)

            assertEquals(item.right(), SyncRowDecoder.decode(rowKey, row).getOrNull()?.content, name)

            val written = SyncFixtures.encoded(item)
            assertEquals(rowKey, written.key, name)
            assertEquals(row - writeFields, asStored(written.fields), name)
        }
    }

    @Test
    fun a_rubric_of_a_deleted_scale_reads_and_writes_as_it_is() {
        val item = SyncFixtures.rubricItem(SyncFixtures.rubricOfDeletedScale, sourceShareId = null)
        val (rowKey, row) = golden("rubrics-one-per-grade")

        assertEquals(item.right(), SyncRowDecoder.decode(rowKey, row).getOrNull()?.content)
        assertEquals(row - writeFields, asStored(SyncFixtures.encoded(item).fields))
    }

    @Test
    fun a_class_tombstone_still_names_the_class() {
        val (rowKey, row) = golden("classes-tombstone")

        val read = SyncRowDecoder.decode(rowKey, row).getOrNull()

        assertEquals(SyncFixtures.schoolClass.right(), read?.content)
        assertEquals(1_782_500_100_000, read?.deletedAt)
    }

    @Test
    fun a_rubric_tombstone_still_holds_the_rubric() {
        val (rowKey, row) = golden("rubrics-tombstone")

        val read = SyncRowDecoder.decode(rowKey, row).getOrNull()

        assertEquals(SyncFixtures.allItems.filterIsInstance<SyncItem.Rubric>().single().right(), read?.content)
        assertEquals(1_782_500_100_000, read?.deletedAt)
    }
}
