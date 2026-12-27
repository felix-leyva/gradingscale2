package de.felixlf.gradingscale2.entities.daos.export

import de.felixlf.gradingscale2.ExportQueries
import de.felixlf.gradingscale2.entities.features.export.ExportTable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal suspend fun ExportQueries.readShareTables(): List<ExportTable> = listOf(readShareOrigins())

private suspend fun ExportQueries.readShareOrigins(): ExportTable =
    exportShareOrigin { shareId, country, city, importedAt ->
        buildJsonObject {
            put("share_id", shareId)
            put("country", country)
            put("city", city)
            put("imported_at", importedAt)
        }
    }.asTable("share_origin")
