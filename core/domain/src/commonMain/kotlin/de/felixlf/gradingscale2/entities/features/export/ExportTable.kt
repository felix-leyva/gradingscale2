package de.felixlf.gradingscale2.entities.features.export

import kotlinx.collections.immutable.ImmutableList
import kotlinx.serialization.json.JsonObject

/** [name] and the row keys are the stored table and column names, so the file can be checked against the database. */
data class ExportTable(
    val name: String,
    val rows: ImmutableList<JsonObject>,
)
