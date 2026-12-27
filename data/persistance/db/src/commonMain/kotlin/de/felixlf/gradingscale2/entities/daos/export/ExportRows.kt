package de.felixlf.gradingscale2.entities.daos.export

import app.cash.sqldelight.Query
import app.cash.sqldelight.async.coroutines.awaitAsList
import de.felixlf.gradingscale2.entities.features.export.ExportTable
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.put

internal suspend fun Query<JsonObject>.asTable(name: String): ExportTable = ExportTable(name, awaitAsList().toImmutableList())

/** JSON has no Infinity or NaN: such a stored value is written as a string, so that the file stays readable. */
internal fun JsonObjectBuilder.putReal(column: String, value: Double?) {
    if (value == null || value.isFinite()) put(column, value) else put(column, value.toString())
}
