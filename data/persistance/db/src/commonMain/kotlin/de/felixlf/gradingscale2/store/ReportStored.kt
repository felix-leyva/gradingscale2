package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.damaged.DamagedDataReporter
import kotlinx.serialization.json.JsonElement

/** A fixed reason: the decoder's messages quote the JSON, which holds the teacher's names and texts. */
internal fun DamagedDataReporter.reportStored(kind: DamagedDataKind, items: List<JsonElement>) {
    items.forEach { item -> report(kind, item.storedId() ?: "without id", "stored value cannot be read") }
}
