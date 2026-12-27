package de.felixlf.gradingscale2.entities.features.export

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The JSON document of "Export my data". Whatever reads it later tells the layout by `format` and `version`. */
object DataExportJson {
    private const val FORMAT = "gradingscale2-export"
    private const val VERSION = 1

    fun encode(snapshot: DataSnapshot, exportedAt: String, appVersionCode: String): String {
        val document = buildJsonObject {
            put("format", FORMAT)
            put("version", VERSION)
            put("exportedAt", exportedAt)
            put("appVersionCode", appVersionCode)
            put("databaseSchemaVersion", snapshot.schemaVersion)
            put("tables", tablesByName(snapshot))
        }
        return Json.encodeToString(JsonObject.serializer(), document)
    }

    private fun tablesByName(snapshot: DataSnapshot): JsonObject =
        JsonObject(snapshot.tables.associate { table -> table.name to JsonArray(table.rows) })
}
