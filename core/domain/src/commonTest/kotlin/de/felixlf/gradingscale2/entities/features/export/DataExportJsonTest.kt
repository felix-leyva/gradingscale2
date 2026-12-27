package de.felixlf.gradingscale2.entities.features.export

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class DataExportJsonTest {

    private val row = JsonObject(
        mapOf("id" to JsonPrimitive("a"), "name" to JsonPrimitive("Änne \"A\"\n,;"), "subject" to JsonNull, "weight" to JsonPrimitive(0.5)),
    )
    private val snapshot = DataSnapshot(
        schemaVersion = 42L,
        tables = persistentListOf(
            ExportTable("zeta", persistentListOf(row, JsonObject(mapOf("id" to JsonPrimitive("b"))))),
            ExportTable("alpha", persistentListOf()),
        ),
    )

    private fun encoded(): JsonObject =
        Json.parseToJsonElement(DataExportJson.encode(snapshot, exportedAt = "2026-12-27T10:15:30Z", appVersionCode = "77")).jsonObject

    @Test
    fun the_header_says_what_the_file_is_and_where_it_came_from() {
        val document = encoded()

        assertEquals(
            listOf("format", "version", "exportedAt", "appVersionCode", "databaseSchemaVersion", "tables"),
            document.keys.toList(),
        )
        assertEquals(JsonPrimitive("gradingscale2-export"), document["format"])
        assertEquals(JsonPrimitive(1), document["version"])
        assertEquals(JsonPrimitive("2026-12-27T10:15:30Z"), document["exportedAt"])
        assertEquals(JsonPrimitive("77"), document["appVersionCode"])
        assertEquals(JsonPrimitive(42L), document["databaseSchemaVersion"])
    }

    @Test
    fun tables_keep_their_order_and_rows_and_an_empty_table_is_an_empty_list() {
        val tables = encoded().getValue("tables").jsonObject

        assertEquals(listOf("zeta", "alpha"), tables.keys.toList())
        assertEquals(JsonArray(snapshot.tables[0].rows), tables["zeta"])
        assertEquals(JsonArray(emptyList()), tables["alpha"])
    }
}
